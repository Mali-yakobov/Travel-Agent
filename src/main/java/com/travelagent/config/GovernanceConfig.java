package com.travelagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@ConfigurationProperties(prefix = "governance")
@Data
public class GovernanceConfig {

    private CostConfig cost = new CostConfig();
    private PolicyConfig policy = new PolicyConfig();
    private TracingConfig tracing = new TracingConfig();
    private SandboxConfig sandbox = new SandboxConfig();

    @Data
    public static class CostConfig {
        private double maxPerRequest = 1.0;
        private double maxPerUserDaily = 50.0;
        private double maxPerUserMonthly = 500.0;
        private double alertThreshold = 0.8;
    }

    @Data
    public static class PolicyConfig {
        private int maxTokens = 4000;
        private List<String> allowedModels = List.of("gpt-4", "gpt-3.5-turbo", "claude-3-sonnet");
        private List<String> blockedContentCategories = List.of("harmful", "illegal", "pii");
        private boolean requireContentFiltering = true;
    }

    @Data
    public static class TracingConfig {
        private boolean enabled = true;
        private double sampleRate = 1.0;
        private long exportInterval = 5000;
    }

    @Data
    public static class SandboxConfig {
        private boolean enabled = true;
        private int timeoutSeconds = 30;
        private int maxMemoryMb = 512;
        private List<String> allowedOperations = List.of("read", "compute");
        private List<String> blockedOperations = List.of("file-write", "network-external", "system-call");
    }
}
