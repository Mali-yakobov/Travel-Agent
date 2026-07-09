package com.travelagent.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BudgetSuggestion {

    private String requestId;
    private CurrencyInfo currency;
    private InsuranceInfo insurance;
    private CostBreakdown costBreakdown;
    private String savingsTips;
    private GovernanceMetrics governanceMetrics;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CurrencyInfo {
        private String localCurrency;
        private double exchangeRate;
        private String paymentAdvice;
        private String atmAvailability;
        private String raw;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InsuranceInfo {
        private String recommendedCoverage;
        private double estimatedPremium;
        private List<String> keyCovers;
        private String raw;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CostBreakdown {
        private double flightEstimate;
        private double accommodationEstimate;
        private double activitiesEstimate;
        private double diningEstimate;
        private double insuranceEstimate;
        private double contingencyBuffer;
        private double totalEstimate;
        private String currency;
        private String summary;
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
