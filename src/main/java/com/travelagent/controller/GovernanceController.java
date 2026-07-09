package com.travelagent.controller;

import com.travelagent.config.GovernanceConfig;
import com.travelagent.governance.CostTracker;
import com.travelagent.governance.SecurityEventTracker;
import com.travelagent.governance.TracingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/governance")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class GovernanceController {

    private final GovernanceConfig governanceConfig;
    private final CostTracker costTracker;
    private final TracingService tracingService;
    private final SecurityEventTracker securityEventTracker;

    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getConfig() {
        Map<String, Object> cost = new HashMap<>();
        cost.put("maxPerRequest", governanceConfig.getCost().getMaxPerRequest());
        cost.put("maxPerUserDaily", governanceConfig.getCost().getMaxPerUserDaily());
        cost.put("maxPerUserMonthly", governanceConfig.getCost().getMaxPerUserMonthly());
        cost.put("alertThreshold", governanceConfig.getCost().getAlertThreshold());

        Map<String, Object> policy = new HashMap<>();
        policy.put("maxTokens", governanceConfig.getPolicy().getMaxTokens());
        policy.put("allowedModels", governanceConfig.getPolicy().getAllowedModels());
        policy.put("blockedContentCategories", governanceConfig.getPolicy().getBlockedContentCategories());
        policy.put("requireContentFiltering", governanceConfig.getPolicy().isRequireContentFiltering());

        Map<String, Object> tracing = new HashMap<>();
        tracing.put("enabled", governanceConfig.getTracing().isEnabled());
        tracing.put("sampleRate", governanceConfig.getTracing().getSampleRate());
        tracing.put("exportInterval", governanceConfig.getTracing().getExportInterval());

        Map<String, Object> sandbox = new HashMap<>();
        sandbox.put("enabled", governanceConfig.getSandbox().isEnabled());
        sandbox.put("timeoutSeconds", governanceConfig.getSandbox().getTimeoutSeconds());
        sandbox.put("maxMemoryMb", governanceConfig.getSandbox().getMaxMemoryMb());
        sandbox.put("allowedOperations", governanceConfig.getSandbox().getAllowedOperations());
        sandbox.put("blockedOperations", governanceConfig.getSandbox().getBlockedOperations());

        Map<String, Object> config = new HashMap<>();
        config.put("cost", cost);
        config.put("policy", policy);
        config.put("tracing", tracing);
        config.put("sandbox", sandbox);
        return ResponseEntity.ok(config);
    }

    @GetMapping("/costs/{userId}")
    public ResponseEntity<Map<String, Object>> getUserCosts(@PathVariable String userId) {
        Map<String, Object> costs = new HashMap<>();
        costs.put("dailyCost", costTracker.getDailyCost(userId));
        costs.put("monthlyCost", costTracker.getMonthlyCost(userId));
        costs.put("dailyLimit", governanceConfig.getCost().getMaxPerUserDaily());
        costs.put("monthlyLimit", governanceConfig.getCost().getMaxPerUserMonthly());
        costs.put("localRequestCount", costTracker.getLocalRequestCount(userId));
        costs.put("localCostSaved", costTracker.getLocalRequestCount(userId) * 0.02);
        
        double dailyPercentage = (costTracker.getDailyCost(userId) / 
                governanceConfig.getCost().getMaxPerUserDaily()) * 100;
        double monthlyPercentage = (costTracker.getMonthlyCost(userId) / 
                governanceConfig.getCost().getMaxPerUserMonthly()) * 100;
        
        costs.put("dailyUsagePercentage", dailyPercentage);
        costs.put("monthlyUsagePercentage", monthlyPercentage);
        
        return ResponseEntity.ok(costs);
    }

    @GetMapping("/traces")
    public ResponseEntity<List<TracingService.TraceData>> getRecentTraces(
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(tracingService.getRecentTraces(limit));
    }

    @GetMapping("/traces/{traceId}")
    public ResponseEntity<TracingService.TraceData> getTrace(@PathVariable String traceId) {
        TracingService.TraceData trace = tracingService.getTrace(traceId);
        if (trace != null) {
            return ResponseEntity.ok(trace);
        }
        return ResponseEntity.notFound().build();
    }

    @GetMapping("/security-events")
    public ResponseEntity<Map<String, Object>> getSecurityEvents(
            @RequestParam(defaultValue = "50") int limit) {
        Map<String, Object> result = new HashMap<>();
        result.put("events", securityEventTracker.getRecent(limit));
        result.put("totalBlocked",      securityEventTracker.getTotalBlocked());
        result.put("sqlBlocked",        securityEventTracker.getSqlBlocked());
        result.put("injectionBlocked",  securityEventTracker.getInjectionBlocked());
        result.put("validationBlocked", securityEventTracker.getValidationBlocked());
        return ResponseEntity.ok(result);
    }
}
