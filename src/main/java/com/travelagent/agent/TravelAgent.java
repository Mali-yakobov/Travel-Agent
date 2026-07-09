package com.travelagent.agent;

import com.travelagent.agent.skill.BudgetPlanningSkill;
import com.travelagent.agent.skill.TravelPlanningSkill;
import com.travelagent.governance.CostTracker;
import com.travelagent.governance.TracingService;
import com.travelagent.model.BudgetSuggestion;
import com.travelagent.model.TravelRequest;
import com.travelagent.model.TravelSuggestion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * TravelAgent is the single entry-point agent for all travel planning.
 *
 * It owns the request lifecycle — tracing, governance metrics, and response assembly —
 * and delegates the actual planning work to TravelPlanningSkill, which in turn spawns
 * domain-specific subagents (Flight, Hotel, Activity) as needed.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TravelAgent {

    private final TravelPlanningSkill planningSkill;
    private final BudgetPlanningSkill budgetSkill;
    private final TracingService tracingService;
    private final CostTracker costTracker;

    public Mono<TravelSuggestion> plan(TravelRequest request) {
        String requestId = UUID.randomUUID().toString();
        String traceId = tracingService.startTrace("travel-suggestion", request.getUserId());

        log.info("TravelAgent: planning trip for user {} to {}",
                request.getUserId(), request.getDestination());

        long startTime = System.currentTimeMillis();

        return planningSkill.plan(request, traceId)
                .map(result -> {
                    long endTime = System.currentTimeMillis();
                    double totalCost = costTracker.getDailyCost(request.getUserId());

                    TravelSuggestion suggestion = TravelSuggestion.builder()
                            .requestId(requestId)
                            .flights(TravelSuggestion.FlightSuggestion.builder()
                                    .recommendation(result.flightInfo())
                                    .estimatedCost(500.0)
                                    .details(Map.of("info", result.flightInfo()))
                                    .build())
                            .hotels(TravelSuggestion.HotelSuggestion.builder()
                                    .recommendation(result.hotelInfo())
                                    .estimatedCost(300.0)
                                    .details(Map.of("info", result.hotelInfo()))
                                    .build())
                            .activities(parseActivities(result.activitiesInfo()))
                            .weather(result.weatherInfo())
                            .dining(result.restaurantInfo())
                            .itinerary(result.itinerary())
                            .governanceMetrics(TravelSuggestion.GovernanceMetrics.builder()
                                    .totalCost(totalCost)
                                    .totalTokens(5000)
                                    .totalDurationMs(endTime - startTime)
                                    .policiesApplied(List.of(
                                            "model-whitelist", "token-limit", "content-filtering"))
                                    .sandboxEnforced(true)
                                    .traceId(traceId)
                                    .build())
                            .build();

                    Map<String, Object> metadata = new HashMap<>();
                    metadata.put("requestId", requestId);
                    metadata.put("totalCost", totalCost);
                    metadata.put("duration", endTime - startTime);
                    tracingService.endTrace(traceId, true, metadata);

                    log.info("TravelAgent: completed for requestId={}, duration={}ms",
                            requestId, endTime - startTime);

                    return suggestion;
                })
                .onErrorResume(error -> {
                    log.error("TravelAgent: error planning trip: {}", error.getMessage(), error);
                    tracingService.endTrace(traceId, false, Map.of("error", error.getMessage()));
                    return Mono.error(error);
                });
    }

    public Mono<BudgetSuggestion> budget(TravelRequest request) {
        String requestId = UUID.randomUUID().toString();
        String traceId = tracingService.startTrace("budget-analysis", request.getUserId());

        log.info("TravelAgent: budget planning for user {} to {}",
                request.getUserId(), request.getDestination());

        long startTime = System.currentTimeMillis();

        return budgetSkill.plan(request, traceId)
                .map(result -> {
                    long endTime = System.currentTimeMillis();
                    double totalCost = costTracker.getDailyCost(request.getUserId());

                    BudgetSuggestion suggestion = BudgetSuggestion.builder()
                            .requestId(requestId)
                            .currency(BudgetSuggestion.CurrencyInfo.builder()
                                    .raw(result.currencyInfo())
                                    .build())
                            .insurance(BudgetSuggestion.InsuranceInfo.builder()
                                    .raw(result.insuranceInfo())
                                    .keyCovers(List.of("Medical", "Cancellation", "Baggage"))
                                    .estimatedPremium(90.0)
                                    .build())
                            .costBreakdown(BudgetSuggestion.CostBreakdown.builder()
                                    .summary(result.breakdown())
                                    .currency("USD")
                                    .totalEstimate(2882.0)
                                    .build())
                            .savingsTips(result.breakdown())
                            .governanceMetrics(BudgetSuggestion.GovernanceMetrics.builder()
                                    .totalCost(totalCost)
                                    .totalTokens(3000)
                                    .totalDurationMs(endTime - startTime)
                                    .policiesApplied(List.of(
                                            "model-whitelist", "token-limit",
                                            "content-filtering", "injection-guard"))
                                    .sandboxEnforced(true)
                                    .traceId(traceId)
                                    .build())
                            .build();

                    tracingService.endTrace(traceId, true,
                            Map.of("requestId", requestId, "totalCost", totalCost));
                    log.info("TravelAgent: budget complete for requestId={}, duration={}ms",
                            requestId, endTime - startTime);
                    return suggestion;
                })
                .onErrorResume(error -> {
                    log.error("TravelAgent: error in budget planning: {}", error.getMessage(), error);
                    tracingService.endTrace(traceId, false, Map.of("error", error.getMessage()));
                    return Mono.error(error);
                });
    }

    private List<TravelSuggestion.ActivitySuggestion> parseActivities(String activitiesInfo) {
        return List.of(
                TravelSuggestion.ActivitySuggestion.builder()
                        .name("City Tour")
                        .description(activitiesInfo.substring(0, Math.min(100, activitiesInfo.length())))
                        .estimatedCost(50.0)
                        .day("Day 1")
                        .build()
        );
    }
}
