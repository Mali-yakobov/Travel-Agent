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
public class FlightSubAgent extends BaseAgent implements SubAgent {

    @Value("${agents.subagents.flight.model}")
    private String model;

    @Value("${agents.subagents.flight.temperature}")
    private double temperature;

    @Value("${agents.subagents.flight.max-tokens}")
    private int maxTokens;

    public FlightSubAgent(LiteLLMGateway liteLLMGateway, CostTracker costTracker,
                          PolicyEnforcer policyEnforcer, SandboxEnforcer sandboxEnforcer,
                          TracingService tracingService) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
    }

    @Override
    public String getSubAgentName() {
        return "FlightSubAgent";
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
        return "You are a flight booking expert. Provide flight recommendations including " +
               "airlines, routes, layovers, and estimated costs. Be specific and practical.";
    }

    @Override
    public Mono<String> execute(TravelRequest request, String traceId) {
        log.info("FlightSubAgent: processing request for {}", request.getDestination());

        String prompt = String.format(
                "Suggest flights for a trip to %s from %s to %s for %d travelers. " +
                "Budget consideration: %s. Preferences: %s. " +
                "Provide specific airline recommendations with estimated costs.",
                request.getDestination(),
                request.getStartDate(),
                request.getEndDate(),
                request.getTravelers(),
                request.getBudget(),
                request.getPreferences()
        );

        return executeRequest(request.getUserId(), prompt, traceId);
    }
}
