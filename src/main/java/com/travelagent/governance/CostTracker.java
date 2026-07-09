package com.travelagent.governance;

import com.travelagent.config.GovernanceConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;

@Component
@RequiredArgsConstructor
@Slf4j
public class CostTracker {

    private final GovernanceConfig governanceConfig;

    private static final Set<String> LOCAL_MODELS = Set.of(
            "llama3.2", "llama3", "llama2", "mistral", "gemma3", "gemma2", "phi3",
            "codellama", "qwen2", "deepseek-r1", "nomic-embed-text"
    );

    private final Map<String, UserCostData> userCosts = new ConcurrentHashMap<>();

    public static boolean isLocalModel(String model) {
        if (model == null) return false;
        String lower = model.toLowerCase();
        return LOCAL_MODELS.contains(lower) || lower.startsWith("ollama/");
    }

    public boolean canProceed(String userId, double estimatedCost) {
        UserCostData costData = userCosts.computeIfAbsent(userId, k -> new UserCostData());
        
        if (estimatedCost > governanceConfig.getCost().getMaxPerRequest()) {
            log.warn("Request cost ${} exceeds max per request ${} for user {}", 
                    estimatedCost, governanceConfig.getCost().getMaxPerRequest(), userId);
            return false;
        }

        double dailyTotal = costData.getDailyTotal();
        double monthlyTotal = costData.getMonthlyTotal();

        if (dailyTotal + estimatedCost > governanceConfig.getCost().getMaxPerUserDaily()) {
            log.warn("Daily cost limit exceeded for user {}: current=${}, limit=${}", 
                    userId, dailyTotal, governanceConfig.getCost().getMaxPerUserDaily());
            return false;
        }

        if (monthlyTotal + estimatedCost > governanceConfig.getCost().getMaxPerUserMonthly()) {
            log.warn("Monthly cost limit exceeded for user {}: current=${}, limit=${}", 
                    userId, monthlyTotal, governanceConfig.getCost().getMaxPerUserMonthly());
            return false;
        }

        double dailyThreshold = governanceConfig.getCost().getMaxPerUserDaily() * 
                governanceConfig.getCost().getAlertThreshold();
        if (dailyTotal + estimatedCost > dailyThreshold) {
            log.info("User {} approaching daily cost limit: ${} / ${}", 
                    userId, dailyTotal + estimatedCost, governanceConfig.getCost().getMaxPerUserDaily());
        }

        return true;
    }

    public void recordCost(String userId, double actualCost, String model) {
        UserCostData costData = userCosts.computeIfAbsent(userId, k -> new UserCostData());
        if (isLocalModel(model)) {
            costData.addLocalRequest();
            log.debug("Local model request (free) recorded for user {} via {}", userId, model);
        } else {
            costData.addCost(actualCost);
            log.debug("Recorded cost ${} for user {} (model={}). Daily: ${}, Monthly: ${}", 
                    actualCost, userId, model, costData.getDailyTotal(), costData.getMonthlyTotal());
        }
    }

    public void recordCost(String userId, double actualCost) {
        recordCost(userId, actualCost, null);
    }

    public double getDailyCost(String userId) {
        return userCosts.getOrDefault(userId, new UserCostData()).getDailyTotal();
    }

    public double getMonthlyCost(String userId) {
        return userCosts.getOrDefault(userId, new UserCostData()).getMonthlyTotal();
    }

    public long getLocalRequestCount(String userId) {
        return userCosts.getOrDefault(userId, new UserCostData()).getLocalRequestCount();
    }

    private static class UserCostData {
        private final Map<LocalDate, DoubleAdder> dailyCosts = new ConcurrentHashMap<>();
        private final DoubleAdder monthlyTotal = new DoubleAdder();
        private final LongAdder localRequests = new LongAdder();
        private LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);

        public void addCost(double cost) {
            LocalDate today = LocalDate.now();
            
            if (!today.withDayOfMonth(1).equals(currentMonth)) {
                monthlyTotal.reset();
                dailyCosts.clear();
                currentMonth = today.withDayOfMonth(1);
            }

            dailyCosts.computeIfAbsent(today, k -> new DoubleAdder()).add(cost);
            monthlyTotal.add(cost);
        }

        public void addLocalRequest() {
            localRequests.increment();
        }

        public long getLocalRequestCount() {
            return localRequests.sum();
        }

        public double getDailyTotal() {
            LocalDate today = LocalDate.now();
            DoubleAdder adder = dailyCosts.get(today);
            return adder == null ? 0.0 : adder.sum();
        }

        public double getMonthlyTotal() {
            return monthlyTotal.sum();
        }
    }
}
