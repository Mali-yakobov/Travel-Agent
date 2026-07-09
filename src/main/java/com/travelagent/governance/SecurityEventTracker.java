package com.travelagent.governance;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory log of security events (blocked requests).
 * Keeps the last 200 events; thread-safe via synchronized access.
 */
@Component
@Slf4j
public class SecurityEventTracker {

    private static final int MAX_EVENTS = 200;

    private final Deque<SecurityEvent> events = new ArrayDeque<>();
    private final AtomicLong totalBlocked   = new AtomicLong(0);
    private final AtomicLong sqlBlocked     = new AtomicLong(0);
    private final AtomicLong injectionBlocked = new AtomicLong(0);
    private final AtomicLong validationBlocked = new AtomicLong(0);

    public enum EventType {
        SQL_INJECTION,
        PROMPT_INJECTION,
        VALIDATION_FAILURE
    }

    public record SecurityEvent(
            String id,
            Instant timestamp,
            EventType type,
            String userId,
            String field,
            String sanitizedSnippet,   // first 60 chars of the offending value, truncated
            String endpoint
    ) {}

    public void record(EventType type, String userId, String field,
                       String rawValue, String endpoint) {
        String snippet = rawValue == null ? ""
                : rawValue.substring(0, Math.min(60, rawValue.length()))
                          .replaceAll("[\\r\\n]+", "↵");   // make newlines printable

        SecurityEvent event = new SecurityEvent(
                java.util.UUID.randomUUID().toString().substring(0, 8),
                Instant.now(),
                type,
                userId != null ? userId : "unknown",
                field,
                snippet,
                endpoint
        );

        synchronized (events) {
            if (events.size() >= MAX_EVENTS) events.pollFirst();
            events.addLast(event);
        }

        totalBlocked.incrementAndGet();
        switch (type) {
            case SQL_INJECTION   -> sqlBlocked.incrementAndGet();
            case PROMPT_INJECTION -> injectionBlocked.incrementAndGet();
            case VALIDATION_FAILURE -> validationBlocked.incrementAndGet();
        }

        log.warn("SECURITY EVENT [{}] user={} field={} snippet=[{}]",
                type, event.userId(), field, snippet);
    }

    /** Returns events newest-first, up to {@code limit}. */
    public List<SecurityEvent> getRecent(int limit) {
        synchronized (events) {
            return events.stream()
                    .sorted((a, b) -> b.timestamp().compareTo(a.timestamp()))
                    .limit(limit)
                    .toList();
        }
    }

    public long getTotalBlocked()      { return totalBlocked.get(); }
    public long getSqlBlocked()        { return sqlBlocked.get(); }
    public long getInjectionBlocked()  { return injectionBlocked.get(); }
    public long getValidationBlocked() { return validationBlocked.get(); }
}
