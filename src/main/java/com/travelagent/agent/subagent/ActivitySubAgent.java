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
public class ActivitySubAgent extends BaseAgent implements SubAgent {

    @Value("${agents.subagents.activity.model}")
    private String model;

    @Value("${agents.subagents.activity.temperature}")
    private double temperature;

    @Value("${agents.subagents.activity.max-tokens}")
    private int maxTokens;

    public ActivitySubAgent(LiteLLMGateway liteLLMGateway, CostTracker costTracker,
                            PolicyEnforcer policyEnforcer, SandboxEnforcer sandboxEnforcer,
                            TracingService tracingService) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
    }

    @Override
    public String getSubAgentName() {
        return "ActivitySubAgent";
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
        return "You are a local activities and experiences expert. Suggest activities, " +
               "tours, restaurants, and attractions based on destination and traveler preferences.";
    }

    @Override
    public Mono<String> execute(TravelRequest request, String traceId) {
        log.info("ActivitySubAgent: processing request for {}", request.getDestination());

        String prompt = String.format(
                "Suggest activities and experiences in %s for %d travelers. " +
                "Trip dates: %s to %s. Budget: %s. Preferences: %s. " +
                "Include diverse options: sightseeing, dining, entertainment, and local experiences. " +
                "Provide activity names, descriptions, and estimated costs.",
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
