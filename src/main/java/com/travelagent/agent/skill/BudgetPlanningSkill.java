package com.travelagent.agent.skill;

import com.travelagent.agent.BaseAgent;
import com.travelagent.agent.subagent.CurrencySubAgent;
import com.travelagent.agent.subagent.InsuranceSubAgent;
import com.travelagent.gateway.LiteLLMGateway;
import com.travelagent.governance.CostTracker;
import com.travelagent.governance.PolicyEnforcer;
import com.travelagent.governance.SandboxEnforcer;
import com.travelagent.governance.TracingService;
import com.travelagent.model.BudgetSuggestion;
import com.travelagent.model.TravelRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * BudgetPlanningSkill is the second skill in the system, demonstrating a multi-skill architecture.
 *
 * Workflow:
 *   Step 1 — dispatch CurrencySubAgent and InsuranceSubAgent in parallel
 *   Step 2 — synthesize their outputs into a complete budget breakdown via its own LLM call
 *
 * Invoked by TravelAgent via the /api/travel/budget endpoint.
 */
@Component
@Slf4j
public class BudgetPlanningSkill extends BaseAgent {

    private final CurrencySubAgent currencySubAgent;
    private final InsuranceSubAgent insuranceSubAgent;

    @Value("${agents.budget-skill.model}")
    private String model;

    @Value("${agents.budget-skill.temperature}")
    private double temperature;

    @Value("${agents.budget-skill.max-tokens}")
    private int maxTokens;

    public BudgetPlanningSkill(
            LiteLLMGateway liteLLMGateway,
            CostTracker costTracker,
            PolicyEnforcer policyEnforcer,
            SandboxEnforcer sandboxEnforcer,
            TracingService tracingService,
            CurrencySubAgent currencySubAgent,
            InsuranceSubAgent insuranceSubAgent) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
        this.currencySubAgent = currencySubAgent;
        this.insuranceSubAgent = insuranceSubAgent;
    }

    @Override
    protected String getAgentName() { return "BudgetPlanningSkill"; }

    @Override
    protected String getModel() { return model; }

    @Override
    protected double getTemperature() { return temperature; }

    @Override
    protected int getMaxTokens() { return maxTokens; }

    @Override
    protected String getSystemPrompt() {
        return "You are a travel budget planning expert. Produce clear, numbered cost breakdowns " +
               "covering flights, accommodation, activities, dining, insurance, and a 10% contingency. " +
               "Include actionable savings tips tailored to the destination and traveler count.";
    }

    /**
     * Runs both subagents in parallel then synthesizes a BudgetPlanResult.
     */
    public Mono<BudgetPlanResult> plan(TravelRequest request, String traceId) {
        log.info("BudgetPlanningSkill: dispatching 2 subagents in parallel for {}",
                request.getDestination());

        return Mono.zip(
                currencySubAgent.execute(request, traceId),
                insuranceSubAgent.execute(request, traceId)
                        .delaySubscription(Duration.ofMillis(800))
        ).flatMap(tuple -> {
            String currencyInfo  = tuple.getT1();
            String insuranceInfo = tuple.getT2();

            log.info("BudgetPlanningSkill: subagents complete, synthesizing budget breakdown");

            long tripDays = request.getStartDate() != null && request.getEndDate() != null
                    ? ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate()) : 7;

            String synthesisPrompt = String.format(
                    "Create a detailed budget breakdown for a %d-night trip to %s for %d traveler(s). " +
                    "Declared budget: %s. Preferences: %s.\n\n" +
                    "CURRENCY & PAYMENT INFO:\n%s\n\n" +
                    "INSURANCE INFO:\n%s\n\n" +
                    "Provide:\n" +
                    "1. Line-item cost estimates (flights, accommodation, activities, dining, insurance, 10%% contingency)\n" +
                    "2. Total estimated cost vs declared budget — are they within budget?\n" +
                    "3. Top 5 money-saving tips specific to %s\n" +
                    "4. Best time to book each component for the best price",
                    tripDays, request.getDestination(), request.getTravelers(),
                    request.getBudget(), request.getPreferences(),
                    currencyInfo, insuranceInfo,
                    request.getDestination()
            );

            return executeRequest(request.getUserId(), synthesisPrompt, traceId)
                    .map(breakdown -> new BudgetPlanResult(currencyInfo, insuranceInfo, breakdown));
        });
    }

    /** All outputs from a single plan() invocation. */
    public record BudgetPlanResult(
            String currencyInfo,
            String insuranceInfo,
            String breakdown
    ) {}
}
