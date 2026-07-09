package com.travelagent.governance;

import com.travelagent.config.GovernanceConfig;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.StatusCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
@Slf4j
public class TracingService {

    private final GovernanceConfig governanceConfig;
    private final Map<String, TraceData> traces = new ConcurrentHashMap<>();

    public String startTrace(String operation, String userId) {
        if (!governanceConfig.getTracing().isEnabled()) {
            return UUID.randomUUID().toString();
        }

        String traceId = UUID.randomUUID().toString();
        TraceData traceData = new TraceData(traceId, operation, userId, System.currentTimeMillis());
        traces.put(traceId, traceData);
        
        log.debug("Started trace: id={}, operation={}, user={}", traceId, operation, userId);
        return traceId;
    }

    public void addSpan(String traceId, String spanName, Map<String, Object> attributes) {
        if (!governanceConfig.getTracing().isEnabled()) {
            return;
        }

        TraceData trace = traces.get(traceId);
        if (trace != null) {
            SpanData span = new SpanData(spanName, System.currentTimeMillis(), attributes);
            trace.addSpan(span);
            log.debug("Added span to trace {}: {}", traceId, spanName);
        }
    }

    public void endTrace(String traceId, boolean success, Map<String, Object> metadata) {
        if (!governanceConfig.getTracing().isEnabled()) {
            return;
        }

        TraceData trace = traces.get(traceId);
        if (trace != null) {
            trace.end(success, metadata);
            log.debug("Ended trace: id={}, success={}, duration={}ms", 
                    traceId, success, trace.getDuration());
        }
    }

    public TraceData getTrace(String traceId) {
        return traces.get(traceId);
    }

    public List<TraceData> getAllTraces() {
        return new ArrayList<>(traces.values());
    }

    public List<TraceData> getRecentTraces(int limit) {
        return traces.values().stream()
                .sorted(Comparator.comparing(TraceData::getStartTime).reversed())
                .limit(limit)
                .toList();
    }

    public static class TraceData {
        private final String traceId;
        private final String operation;
        private final String userId;
        private final long startTime;
        private Long endTime;
        private boolean success;
        private final List<SpanData> spans = new ArrayList<>();
        private Map<String, Object> metadata = new HashMap<>();

        public TraceData(String traceId, String operation, String userId, long startTime) {
            this.traceId = traceId;
            this.operation = operation;
            this.userId = userId;
            this.startTime = startTime;
        }

        public void addSpan(SpanData span) {
            spans.add(span);
        }

        public void end(boolean success, Map<String, Object> metadata) {
            this.endTime = System.currentTimeMillis();
            this.success = success;
            if (metadata != null) {
                this.metadata.putAll(metadata);
            }
        }

        public long getDuration() {
            return endTime != null ? endTime - startTime : System.currentTimeMillis() - startTime;
        }

        public String getTraceId() { return traceId; }
        public String getOperation() { return operation; }
        public String getUserId() { return userId; }
        public long getStartTime() { return startTime; }
        public Long getEndTime() { return endTime; }
        public boolean isSuccess() { return success; }
        public List<SpanData> getSpans() { return Collections.unmodifiableList(spans); }
        public Map<String, Object> getMetadata() { return Collections.unmodifiableMap(metadata); }
    }

    public static class SpanData {
        private final String name;
        private final long timestamp;
        private final Map<String, Object> attributes;

        public SpanData(String name, long timestamp, Map<String, Object> attributes) {
            this.name = name;
            this.timestamp = timestamp;
            this.attributes = attributes != null ? new HashMap<>(attributes) : new HashMap<>();
        }

        public String getName() { return name; }
        public long getTimestamp() { return timestamp; }
        public Map<String, Object> getAttributes() { return Collections.unmodifiableMap(attributes); }
    }
}
