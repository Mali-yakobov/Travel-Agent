package com.travelagent.governance;

import com.travelagent.config.GovernanceConfig;
import com.travelagent.model.AgentRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class PolicyEnforcer {

    private final GovernanceConfig governanceConfig;

    private static final Pattern PII_PATTERN = Pattern.compile(
            "\\b\\d{3}-\\d{2}-\\d{4}\\b|\\b\\d{16}\\b|\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Z|a-z]{2,}\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern HARMFUL_PATTERN = Pattern.compile(
            "\\bharm\\b|\\battack\\b|\\bexploit\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ILLEGAL_PATTERN = Pattern.compile(
            "\\billegal\\b|\\bunlawful\\b", Pattern.CASE_INSENSITIVE);

    // Catches injection attempts that make it past InputSanitizer (e.g. indirect injection
    // via a third-party data source or a model-generated payload reused as input).
    private static final Pattern INJECTION_PATTERN = Pattern.compile(
            "ignore\\s+(?:all\\s+)?(?:previous|above|prior)\\s+instructions?|" +
            "forget\\s+(?:your\\s+)?(?:system|all|previous)|" +
            "you\\s+are\\s+now\\s+|override\\s+(?:your|the)\\s+|" +
            "system\\s*:\\s*|<\\s*/?\\s*(?:system|user|assistant)\\s*>|" +
            "\\[INST\\]|<\\|im_start\\|>|jailbreak|dan\\s+mode",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    public PolicyValidationResult validate(AgentRequest request) {
        List<String> violations = new ArrayList<>();
        List<String> appliedPolicies = new ArrayList<>();

        if (!governanceConfig.getPolicy().getAllowedModels().contains(request.getModel())) {
            violations.add("Model " + request.getModel() + " is not in allowed models list");
        } else {
            appliedPolicies.add("model-whitelist");
        }

        if (request.getMaxTokens() != null && 
            request.getMaxTokens() > governanceConfig.getPolicy().getMaxTokens()) {
            violations.add("Max tokens " + request.getMaxTokens() + 
                    " exceeds limit of " + governanceConfig.getPolicy().getMaxTokens());
        } else {
            appliedPolicies.add("token-limit");
        }

        if (governanceConfig.getPolicy().isRequireContentFiltering()) {
            for (AgentRequest.Message message : request.getMessages()) {
                if (containsBlockedContent(message.getContent())) {
                    violations.add("Message contains blocked content categories");
                    break;
                }
                if (containsInjection(message.getContent())) {
                    violations.add("Prompt injection attempt detected in message");
                    break;
                }
            }
            appliedPolicies.add("content-filtering");
            appliedPolicies.add("injection-guard");
        }

        boolean isValid = violations.isEmpty();
        if (!isValid) {
            log.warn("Policy validation failed for request: {}", violations);
        } else {
            log.debug("Policy validation passed. Applied policies: {}", appliedPolicies);
        }

        return new PolicyValidationResult(isValid, violations, appliedPolicies);
    }

    private boolean containsInjection(String content) {
        if (content == null) return false;
        if (INJECTION_PATTERN.matcher(content).find()) {
            log.warn("Prompt injection pattern detected in AgentRequest message");
            return true;
        }
        return false;
    }

    private boolean containsBlockedContent(String content) {
        if (content == null) {
            return false;
        }

        if (governanceConfig.getPolicy().getBlockedContentCategories().contains("pii")) {
            if (PII_PATTERN.matcher(content).find()) {
                log.warn("PII detected in content");
                return true;
            }
        }

        String lowerContent = content.toLowerCase();
        if (governanceConfig.getPolicy().getBlockedContentCategories().contains("harmful")) {
            if (HARMFUL_PATTERN.matcher(lowerContent).find()) {
                log.warn("Potentially harmful content detected");
                return true;
            }
        }

        if (governanceConfig.getPolicy().getBlockedContentCategories().contains("illegal")) {
            if (ILLEGAL_PATTERN.matcher(lowerContent).find()) {
                log.warn("Potentially illegal content detected");
                return true;
            }
        }

        return false;
    }

    public record PolicyValidationResult(
            boolean isValid,
            List<String> violations,
            List<String> appliedPolicies
    ) {}
}
