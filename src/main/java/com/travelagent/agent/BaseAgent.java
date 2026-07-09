package com.travelagent.agent;

import com.travelagent.gateway.LiteLLMGateway;
import com.travelagent.governance.CostTracker;
import com.travelagent.governance.PolicyEnforcer;
import com.travelagent.governance.SandboxEnforcer;
import com.travelagent.governance.TracingService;
import com.travelagent.model.AgentRequest;
import com.travelagent.model.AgentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Slf4j
public abstract class BaseAgent {

    protected final LiteLLMGateway liteLLMGateway;
    protected final CostTracker costTracker;
    protected final PolicyEnforcer policyEnforcer;
    protected final SandboxEnforcer sandboxEnforcer;
    protected final TracingService tracingService;

    protected abstract String getAgentName();
    protected abstract String getModel();
    protected abstract double getTemperature();
    protected abstract int getMaxTokens();

    protected Mono<String> executeRequest(String userId, String prompt, String traceId) {
        return Mono.fromCallable(() -> {
            double estimatedCost = estimateCost(prompt);
            
            if (!costTracker.canProceed(userId, estimatedCost)) {
                throw new RuntimeException("Cost limit exceeded for user: " + userId);
            }

            AgentRequest request = buildRequest(userId, prompt);

            PolicyEnforcer.PolicyValidationResult policyResult = policyEnforcer.validate(request);
            if (!policyResult.isValid()) {
                throw new RuntimeException("Policy validation failed: " + policyResult.violations());
            }

            Map<String, Object> spanAttrs = new HashMap<>();
            spanAttrs.put("agent", getAgentName());
            spanAttrs.put("model", getModel());
            spanAttrs.put("policies", policyResult.appliedPolicies());
            tracingService.addSpan(traceId, getAgentName() + "-start", spanAttrs);

            return request;
        }).flatMap(request -> {
            return Mono.fromCallable(() -> 
                sandboxEnforcer.executeInSandbox(() -> 
                    liteLLMGateway.sendRequest(request).block(), 
                    getAgentName()
                )
            ).onErrorResume(e -> Mono.error(e));
        }).map(response -> {
            double actualCost = CostTracker.isLocalModel(getModel()) ? 0.0 : calculateCost(response);
            costTracker.recordCost(userId, actualCost, getModel());

            Map<String, Object> spanAttrs = new HashMap<>();
            spanAttrs.put("tokens", response.getUsage().getTotalTokens());
            spanAttrs.put("cost", actualCost);
            spanAttrs.put("model", getModel());
            spanAttrs.put("local", CostTracker.isLocalModel(getModel()));
            tracingService.addSpan(traceId, getAgentName() + "-complete", spanAttrs);

            return response.getChoices().get(0).getMessage().getContent();
        });
    }

    private AgentRequest buildRequest(String userId, String prompt) {
        return AgentRequest.builder()
                .model(getModel())
                .messages(List.of(
                        AgentRequest.Message.builder()
                                .role("system")
                                .content(getSystemPrompt())
                                .build(),
                        AgentRequest.Message.builder()
                                .role("user")
                                .content(prompt)
                                .build()
                ))
                .temperature(getTemperature())
                .maxTokens(getMaxTokens())
                .user(userId)
                .metadata(Map.of("agent", getAgentName()))
                .build();
    }

    protected abstract String getSystemPrompt();

    private double estimateCost(String prompt) {
        if (CostTracker.isLocalModel(getModel())) {
            return 0.0;
        }
        int estimatedTokens = prompt.length() / 4 + getMaxTokens();
        return estimatedTokens * 0.00001;
    }

    private double calculateCost(AgentResponse response) {
        int totalTokens = response.getUsage().getTotalTokens();
        return totalTokens * 0.00001;
    }
}
