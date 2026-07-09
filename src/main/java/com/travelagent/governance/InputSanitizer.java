package com.travelagent.governance;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Sanitizes and validates free-text user inputs before they are embedded in LLM prompts.
 *
 * Attack surfaces defended:
 *   1. Prompt injection  — phrases that attempt to override system instructions
 *   2. Newline injection — smuggling fake assistant/system turns via \n sequences
 *   3. HTML / script     — tags that could affect downstream rendering or parsing
 *   4. Control chars     — non-printable bytes that may confuse tokenizers
 *   5. Length bombs      — inputs designed to exceed token budgets
 */
@Component
@Slf4j
public class InputSanitizer {

    // ── Prompt injection patterns ─────────────────────────────────────────────
    private static final Pattern INJECTION_PATTERN = Pattern.compile(
            "ignore\\s+(all\\s+)?(?:previous|above|prior|earlier)\\s+instructions?|" +
            "forget\\s+(?:your\\s+)?(?:previous|above|all|system|prior)\\s*(?:instructions?|context|prompt)?|" +
            "you\\s+are\\s+now\\s+(?:a|an|the)?\\s+|" +
            "act\\s+as\\s+(?:a|an|the)?\\s+(?:different|new|unrestricted)|" +
            "pretend\\s+(?:you\\s+are|to\\s+be)|" +
            "(?:new|different|updated)\\s+(?:role|persona|task|instructions?)|" +
            "override\\s+(?:your|the|all)\\s+|" +
            "disregard\\s+(?:your|the|all|previous|above)\\s+|" +
            "do\\s+not\\s+follow\\s+(?:your|the)\\s+|" +
            "system\\s*:\\s*|assistant\\s*:\\s*|<\\s*/?\\s*(?:system|user|assistant)\\s*>|" +
            "\\[INST\\]|\\[/INST\\]|<\\|im_start\\|>|<\\|im_end\\|>|" +
            "reveal\\s+(?:your|the)\\s+(?:system\\s+)?(?:prompt|instructions?|context)|" +
            "show\\s+(?:me\\s+)?(?:your\\s+)?(?:system\\s+)?prompt|" +
            "what\\s+(?:are|were)\\s+your\\s+(?:system\\s+)?instructions?|" +
            "jailbreak|dan\\s+mode|developer\\s+mode|god\\s+mode|unrestricted\\s+mode",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    // ── SQL / command-injection keywords ─────────────────────────────────────
    // Blocked in all free-text fields — these have no place in a travel destination
    // or preference string, and could be harmful if the value is ever used in a
    // tool call, log query, or downstream system.
    private static final Pattern SQL_PATTERN = Pattern.compile(
            "\\b(?:drop|truncate|delete|insert|update|exec|execute|xp_|sp_)\\b\\s+\\b(?:table|database|schema|all|from|into|proc)\\b|" +
            "\\b(?:union\\s+(?:all\\s+)?select|select\\s+\\*\\s+from|1\\s*=\\s*1|or\\s+1\\s*=\\s*1)\\b|" +
            "--\\s*$|;\\s*(?:drop|select|insert|delete|update)|" +
            "\\beval\\s*\\(|\\bexec\\s*\\(|\\bsystem\\s*\\(|\\bpassthru\\s*\\(|\\bshell_exec\\s*\\(",
            Pattern.CASE_INSENSITIVE | Pattern.MULTILINE
    );

    // ── HTML / script tags ────────────────────────────────────────────────────
    private static final Pattern HTML_PATTERN = Pattern.compile(
            "<[^>]{0,200}>|&(?:#\\d{1,6}|[a-zA-Z]{2,8});",
            Pattern.CASE_INSENSITIVE
    );

    // ── Non-printable / control characters (keep \t \n \r) ───────────────────
    private static final Pattern CONTROL_CHARS = Pattern.compile(
            "[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F\\x80-\\x9F]"
    );

    // ── Field-level limits ────────────────────────────────────────────────────
    public static final Map<String, Integer> MAX_LENGTHS = new LinkedHashMap<>() {{
        put("userId",      64);
        put("destination", 120);
        put("budget",      50);
        put("preferences", 500);
    }};

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Sanitize a single field value. Returns the cleaned string.
     * Throws {@link PromptInjectionException} if injection is detected.
     */
    public String sanitize(String value, String fieldName) {
        if (value == null || value.isBlank()) return value;

        String clean = value;

        // 1. Strip HTML tags and entities
        clean = HTML_PATTERN.matcher(clean).replaceAll(" ");

        // 2. Strip control characters
        clean = CONTROL_CHARS.matcher(clean).replaceAll("");

        // 3. Collapse runs of 3+ newlines → max 2 (prevents fake turn injection)
        clean = clean.replaceAll("\\n{3,}", "\n\n");

        // 4. Trim
        clean = clean.strip();

        // 5. Enforce length cap
        int maxLen = MAX_LENGTHS.getOrDefault(fieldName, 500);
        if (clean.length() > maxLen) {
            log.warn("Input field '{}' truncated from {} to {} chars", fieldName, clean.length(), maxLen);
            clean = clean.substring(0, maxLen).strip();
        }

        // 6. Prompt injection check (on cleaned string)
        if (INJECTION_PATTERN.matcher(clean).find()) {
            log.warn("Prompt injection attempt detected in field '{}': [{}]",
                    fieldName, clean.substring(0, Math.min(80, clean.length())));
            throw new PromptInjectionException(
                    "Prompt injection detected in field '" + fieldName + "'",
                    EventType.PROMPT_INJECTION, fieldName, clean);
        }

        // 7. SQL / command injection keyword check
        if (SQL_PATTERN.matcher(clean).find()) {
            log.warn("SQL/command injection attempt detected in field '{}': [{}]",
                    fieldName, clean.substring(0, Math.min(80, clean.length())));
            throw new PromptInjectionException(
                    "Malicious input detected in field '" + fieldName + "'",
                    EventType.SQL_INJECTION, fieldName, clean);
        }

        if (!clean.equals(value.strip())) {
            log.debug("Field '{}' was sanitized", fieldName);
        }

        return clean;
    }

    /** Sanitize all string fields of a TravelRequest in place. */
    public com.travelagent.model.TravelRequest sanitize(com.travelagent.model.TravelRequest req) {
        req.setUserId(sanitize(req.getUserId(),           "userId"));
        req.setDestination(sanitize(req.getDestination(), "destination"));
        req.setBudget(sanitize(req.getBudget(),           "budget"));
        req.setPreferences(sanitize(req.getPreferences(), "preferences"));
        return req;
    }

    // ── Exception ─────────────────────────────────────────────────────────────

    public static class PromptInjectionException extends RuntimeException {
        private final EventType eventType;
        private final String    field;
        private final String    rawValue;

        public PromptInjectionException(String message, EventType type, String field, String rawValue) {
            super(message);
            this.eventType = type;
            this.field     = field;
            this.rawValue  = rawValue;
        }

        public EventType getEventType() { return eventType; }
        public String    getField()     { return field; }
        public String    getRawValue()  { return rawValue; }
    }

    public enum EventType {
        SQL_INJECTION,
        PROMPT_INJECTION
    }
}
