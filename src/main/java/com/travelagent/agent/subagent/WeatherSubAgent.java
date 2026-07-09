package com.travelagent.agent.subagent;

import com.travelagent.agent.BaseAgent;
import com.travelagent.gateway.LiteLLMGateway;
import com.travelagent.governance.CostTracker;
import com.travelagent.governance.PolicyEnforcer;
import com.travelagent.governance.SandboxEnforcer;
import com.travelagent.governance.TracingService;
import com.travelagent.model.TravelRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@Slf4j
public class WeatherSubAgent extends BaseAgent implements SubAgent {

    @Value("${agents.subagents.weather.model}")
    private String model;

    @Value("${agents.subagents.weather.temperature}")
    private double temperature;

    @Value("${agents.subagents.weather.max-tokens}")
    private int maxTokens;

    public WeatherSubAgent(LiteLLMGateway liteLLMGateway, CostTracker costTracker,
                           PolicyEnforcer policyEnforcer, SandboxEnforcer sandboxEnforcer,
                           TracingService tracingService) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
    }

    @Override
    public String getSubAgentName() {
        return "WeatherSubAgent";
    }

    @Override
    protected String getAgentName() {
        return getSubAgentName();
    }

    @Override
    protected String getModel() {
        return model;
    }

    @Override
    protected double getTemperature() {
        return temperature;
    }

    @Override
    protected int getMaxTokens() {
        return maxTokens;
    }

    @Override
    protected String getSystemPrompt() {
        return "You are a travel weather expert. Provide accurate seasonal weather forecasts for " +
               "travel destinations, including typical temperatures, precipitation, and practical " +
               "packing advice. Help travelers know what to expect and how to prepare.";
    }

    @Override
    public Mono<String> execute(TravelRequest request, String traceId) {
        log.info("WeatherSubAgent: processing request for {}", request.getDestination());

        String prompt = String.format(
                "Provide a weather forecast and packing guide for %s from %s to %s for %d travelers. " +
                "Include: typical temperatures (day/night), precipitation likelihood, " +
                "clothing recommendations, and any weather-related travel tips or warnings. " +
                "Preferences: %s.",
                request.getDestination(),
                request.getStartDate(),
                request.getEndDate(),
                request.getTravelers(),
                request.getPreferences()
        );

        return executeRequest(request.getUserId(), prompt, traceId);
    }
}
