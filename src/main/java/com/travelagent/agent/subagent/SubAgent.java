package com.travelagent.agent.subagent;

import com.travelagent.model.TravelRequest;
import reactor.core.publisher.Mono;

/**
 * Contract for all subagents spawned by TravelPlanningSkill.
 * Each subagent is a focused, single-domain expert invoked in parallel.
 */
public interface SubAgent {
    String getSubAgentName();
    Mono<String> execute(TravelRequest request, String traceId);
}
