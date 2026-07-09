package com.travelagent.agent.skill;

import com.travelagent.agent.BaseAgent;
import com.travelagent.agent.subagent.ActivitySubAgent;
import com.travelagent.agent.subagent.FlightSubAgent;
import com.travelagent.agent.subagent.HotelSubAgent;
import com.travelagent.agent.subagent.RestaurantSubAgent;
import com.travelagent.agent.subagent.WeatherSubAgent;
import com.travelagent.gateway.LiteLLMGateway;
import com.travelagent.governance.CostTracker;
import com.travelagent.governance.PolicyEnforcer;
import com.travelagent.governance.SandboxEnforcer;
import com.travelagent.governance.TracingService;
import com.travelagent.model.TravelRequest;
import com.travelagent.model.TravelSuggestion;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

/**
 * TravelPlanningSkill encapsulates the full trip-planning workflow.
 *
 * Step 1 — dispatch all 5 subagents in parallel:
 *   FlightSubAgent, HotelSubAgent, ActivitySubAgent, WeatherSubAgent, RestaurantSubAgent
 * Step 2 — synthesize their outputs into a day-by-day itinerary via its own LLM call.
 *
 * TravelAgent owns lifecycle concerns (tracing, governance metrics, response assembly);
 * this skill owns the planning logic.
 */
@Component
@Slf4j
public class TravelPlanningSkill extends BaseAgent {

    private final FlightSubAgent flightSubAgent;
    private final HotelSubAgent hotelSubAgent;
    private final ActivitySubAgent activitySubAgent;
    private final WeatherSubAgent weatherSubAgent;
    private final RestaurantSubAgent restaurantSubAgent;

    @Value("${agents.skill.model}")
    private String model;

    @Value("${agents.skill.temperature}")
    private double temperature;

    @Value("${agents.skill.max-tokens}")
    private int maxTokens;

    public TravelPlanningSkill(
            LiteLLMGateway liteLLMGateway,
            CostTracker costTracker,
            PolicyEnforcer policyEnforcer,
            SandboxEnforcer sandboxEnforcer,
            TracingService tracingService,
            FlightSubAgent flightSubAgent,
            HotelSubAgent hotelSubAgent,
            ActivitySubAgent activitySubAgent,
            WeatherSubAgent weatherSubAgent,
            RestaurantSubAgent restaurantSubAgent) {
        super(liteLLMGateway, costTracker, policyEnforcer, sandboxEnforcer, tracingService);
        this.flightSubAgent = flightSubAgent;
        this.hotelSubAgent = hotelSubAgent;
        this.activitySubAgent = activitySubAgent;
        this.weatherSubAgent = weatherSubAgent;
        this.restaurantSubAgent = restaurantSubAgent;
    }

    @Override
    protected String getAgentName() {
        return "TravelPlanningSkill";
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
        return "You are a travel itinerary planning expert. Create comprehensive day-by-day " +
               "itineraries that combine flights, hotels, activities, dining, and weather context " +
               "into a cohesive travel plan. Consider timing, logistics, and traveler preferences.";
    }

    /**
     * Runs the full planning workflow and returns a PlanResult with all domain outputs
     * plus the synthesized itinerary.
     */
    public Mono<PlanResult> plan(TravelRequest request, String traceId) {
        log.info("TravelPlanningSkill: dispatching 5 subagents in parallel for {}",
                request.getDestination());

        // Use the combinator overload so we can zip more than 4 publishers.
        // delaySubscription staggers starts by 800ms each to avoid parallel 429s.
        return Mono.zip(
                List.of(
                        flightSubAgent.execute(request, traceId),
                        hotelSubAgent.execute(request, traceId)
                                .delaySubscription(Duration.ofMillis(800)),
                        activitySubAgent.execute(request, traceId)
                                .delaySubscription(Duration.ofMillis(1600)),
                        weatherSubAgent.execute(request, traceId)
                                .delaySubscription(Duration.ofMillis(2400)),
                        restaurantSubAgent.execute(request, traceId)
                                .delaySubscription(Duration.ofMillis(3200))
                ),
                results -> new RawOutputs(
                        (String) results[0],
                        (String) results[1],
                        (String) results[2],
                        (String) results[3],
                        (String) results[4]
                )
        ).flatMap(raw -> {
            log.info("TravelPlanningSkill: all subagents complete, synthesizing itinerary");

            String synthesisPrompt = String.format(
                    "Create a detailed day-by-day travel itinerary based on:\n\n" +
                    "FLIGHTS:\n%s\n\n" +
                    "ACCOMMODATION:\n%s\n\n" +
                    "ACTIVITIES:\n%s\n\n" +
                    "WEATHER & PACKING:\n%s\n\n" +
                    "DINING & RESTAURANTS:\n%s\n\n" +
                    "Organize these into a cohesive daily schedule with timing, meal suggestions, " +
                    "weather-appropriate clothing notes, and logistics tips.",
                    raw.flightInfo(), raw.hotelInfo(), raw.activitiesInfo(),
                    raw.weatherInfo(), raw.restaurantInfo()
            );

            return executeRequest(request.getUserId(), synthesisPrompt, traceId)
                    .map(itinerarySummary -> {
                        TravelSuggestion.ItinerarySuggestion itinerary =
                                TravelSuggestion.ItinerarySuggestion.builder()
                                        .summary(itinerarySummary)
                                        .dayByDay(List.of("Day 1: Arrival", "Day 2: Exploration"))
                                        .totalEstimatedCost(1000.0)
                                        .build();
                        return new PlanResult(
                                raw.flightInfo(), raw.hotelInfo(), raw.activitiesInfo(),
                                raw.weatherInfo(), raw.restaurantInfo(), itinerary);
                    });
        });
    }

    private record RawOutputs(
            String flightInfo,
            String hotelInfo,
            String activitiesInfo,
            String weatherInfo,
            String restaurantInfo
    ) {}

    /**
     * All outputs produced by a single plan() invocation.
     */
    public record PlanResult(
            String flightInfo,
            String hotelInfo,
            String activitiesInfo,
            String weatherInfo,
            String restaurantInfo,
            TravelSuggestion.ItinerarySuggestion itinerary
    ) {}
}
