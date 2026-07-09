package com.travelagent.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TravelSuggestion {
    private String requestId;
    private FlightSuggestion flights;
    private HotelSuggestion hotels;
    private List<ActivitySuggestion> activities;
    private String weather;
    private String dining;
    private ItinerarySuggestion itinerary;
    private GovernanceMetrics governanceMetrics;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FlightSuggestion {
        private String recommendation;
        private double estimatedCost;
        private Map<String, Object> details;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HotelSuggestion {
        private String recommendation;
        private double estimatedCost;
        private Map<String, Object> details;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivitySuggestion {
        private String name;
        private String description;
        private double estimatedCost;
        private String day;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItinerarySuggestion {
        private String summary;
        private List<String> dayByDay;
        private double totalEstimatedCost;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GovernanceMetrics {
        private double totalCost;
        private int totalTokens;
        private long totalDurationMs;
        private List<String> policiesApplied;
        private boolean sandboxEnforced;
        private String traceId;
    }
}
