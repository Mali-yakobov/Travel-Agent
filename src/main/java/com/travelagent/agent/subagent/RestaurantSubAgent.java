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
public class RestaurantSubAgent extends BaseAgent implements SubAgent {

    @Value("${agents.subagents.restaurant.model}")
    private String model;

    @Value("${agents.subagents.restaurant.temperature}")
    private double temperature;

    @Value("${agents.subagents.restaurant.max-tokens}")
    private int maxTokens;

    public RestaurantSubAgent(LiteLLMGateway liteLLMGateway, CostTracker costTracker,
                              PolicyEnforcer policyEnforcer, SandboxEnforcer sandboxEnforcer,
                              TracingService tracingService) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
    }

    @Override
    public String getSubAgentName() {
        return "RestaurantSubAgent";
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
        return "You are a culinary travel expert specializing in dining recommendations. " +
               "Suggest restaurants, local dishes, food markets, and dining experiences that " +
               "match the destination, traveler budget, and preferences. Include a mix of " +
               "fine dining, local favorites, and street food where appropriate.";
    }

    @Override
    public Mono<String> execute(TravelRequest request, String traceId) {
        log.info("RestaurantSubAgent: processing request for {}", request.getDestination());

        String prompt = String.format(
                "Recommend restaurants and dining experiences in %s for %d travelers " +
                "visiting from %s to %s. Budget: %s. Preferences: %s. " +
                "Include: must-try local dishes, specific restaurant names, price ranges, " +
                "neighborhoods known for food, and any reservation tips.",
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
