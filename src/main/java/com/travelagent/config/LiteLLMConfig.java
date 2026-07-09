package com.travelagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "litellm")
@Data
public class LiteLLMConfig {
    private String baseUrl = "http://localhost:4000";
    private String apiKey;
    private long timeout = 30000;
}
