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
public class CurrencySubAgent extends BaseAgent implements SubAgent {

    @Value("${agents.subagents.currency.model}")
    private String model;

    @Value("${agents.subagents.currency.temperature}")
    private double temperature;

    @Value("${agents.subagents.currency.max-tokens}")
    private int maxTokens;

    public CurrencySubAgent(LiteLLMGateway liteLLMGateway, CostTracker costTracker,
                            PolicyEnforcer policyEnforcer, SandboxEnforcer sandboxEnforcer,
                            TracingService tracingService) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
    }

    @Override
    public String getSubAgentName() { return "CurrencySubAgent"; }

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
        return "You are a travel finance expert. Provide accurate currency exchange information, " +
               "practical ATM and payment advice, and tipping culture for destinations. " +
               "Include current exchange rate context and money-saving tips.";
    }

    @Override
    public Mono<String> execute(TravelRequest request, String traceId) {
        log.info("CurrencySubAgent: processing currency info for {}", request.getDestination());

        String prompt = String.format(
                "Provide currency and payment advice for a trip to %s from %s to %s for %d travelers. " +
                "Budget: %s. Cover: local currency name, approximate exchange rate (from USD), " +
                "best payment methods (card vs cash), ATM availability and fees, tipping culture, " +
                "and any currency exchange tips to save money.",
                request.getDestination(),
                request.getStartDate(),
                request.getEndDate(),
                request.getTravelers(),
                request.getBudget()
        );

        return executeRequest(request.getUserId(), prompt, traceId);
    }
}
