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

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Component
@Slf4j
public class InsuranceSubAgent extends BaseAgent implements SubAgent {

    @Value("${agents.subagents.insurance.model}")
    private String model;

    @Value("${agents.subagents.insurance.temperature}")
    private double temperature;

    @Value("${agents.subagents.insurance.max-tokens}")
    private int maxTokens;

    public InsuranceSubAgent(LiteLLMGateway liteLLMGateway, CostTracker costTracker,
                             PolicyEnforcer policyEnforcer, SandboxEnforcer sandboxEnforcer,
                             TracingService tracingService) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
    }

    @Override
    public String getSubAgentName() { return "InsuranceSubAgent"; }

    @Override
    protected String getAgentName() { return getSubAgentName(); }

    @Override
    protected String getModel() { return model; }

    @Override
    protected double getTemperature() { return temperature; }

    @Override
    protected int getMaxTokens() { return maxTokens; }

    @Override
    protected String getSystemPrompt() {
        return "You are a travel insurance expert. Recommend appropriate coverage levels based on " +
               "destination risk, trip cost, trip duration, and number of travelers. " +
               "Be specific about what to look for in policies and typical premium ranges.";
    }

    @Override
    public Mono<String> execute(TravelRequest request, String traceId) {
        log.info("InsuranceSubAgent: processing insurance info for {}", request.getDestination());

        long tripDays = request.getStartDate() != null && request.getEndDate() != null
                ? ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate())
                : 7;

        String prompt = String.format(
                "Recommend travel insurance for a %d-night trip to %s for %d traveler(s). " +
                "Trip budget: %s. Departure: %s, Return: %s. " +
                "Cover: recommended coverage types (medical, cancellation, baggage, etc.), " +
                "typical premium range, which insurer types to look for, " +
                "any destination-specific health or safety considerations, " +
                "and whether comprehensive vs basic cover is advisable for this trip.",
                tripDays,
                request.getDestination(),
                request.getTravelers(),
                request.getBudget(),
                request.getStartDate(),
                request.getEndDate()
        );

        return executeRequest(request.getUserId(), prompt, traceId);
    }
}
