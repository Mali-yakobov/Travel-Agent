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
public class HotelSubAgent extends BaseAgent implements SubAgent {

    @Value("${agents.subagents.hotel.model}")
    private String model;

    @Value("${agents.subagents.hotel.temperature}")
    private double temperature;

    @Value("${agents.subagents.hotel.max-tokens}")
    private int maxTokens;

    public HotelSubAgent(LiteLLMGateway liteLLMGateway, CostTracker costTracker,
                         PolicyEnforcer policyEnforcer, SandboxEnforcer sandboxEnforcer,
                         TracingService tracingService) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
    }

    @Override
    public String getSubAgentName() {
        return "HotelSubAgent";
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
        return "You are a hotel accommodation expert. Recommend hotels based on location, " +
               "amenities, ratings, and price range. Consider traveler preferences and budget.";
    }

    @Override
    public Mono<String> execute(TravelRequest request, String traceId) {
        log.info("HotelSubAgent: processing request for {}", request.getDestination());

        String prompt = String.format(
                "Recommend hotels in %s for %d travelers from %s to %s. " +
                "Budget: %s. Preferences: %s. " +
                "Include hotel names, locations, amenities, and estimated nightly rates.",
                request.getDestination(),
                request.getTravelers(),
                request.getStartDate(),
                request.getEndDate(),
                request.getBudget(),
                request.getPreferences()
        );

        return executeRequest(request.getUserId(), prompt, traceId);
    }
}
