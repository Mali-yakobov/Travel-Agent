package com.travelagent.gateway;

import com.travelagent.config.LiteLLMConfig;
import com.travelagent.model.AgentRequest;
import com.travelagent.model.AgentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class LiteLLMGateway {

    private final LiteLLMConfig config;
    private final WebClient.Builder webClientBuilder;

    @Value("${demo.mock-responses:false}")
    private boolean mockResponses;

    private static final Map<String, String> MOCK_CONTENT = Map.of(
        "FlightSubAgent",
            "✈️ **Flight Recommendations**\n" +
            "- Air France AF1234: CDG direct, departs 09:15, arrives 11:40 — $520/person\n" +
            "- Delta DL456 via JFK: departs 07:00, arrives 13:20 — $480/person\n" +
            "- Best deal: book 6 weeks ahead for ~$420/person round-trip\n" +
            "Recommendation: Air France nonstop for comfort, Delta if budget is priority.",

        "HotelSubAgent",
            "🏨 **Hotel Recommendations — Paris June 15-20**\n" +
            "- Hotel Le Marais Boutique (★★★★): €180/night, walkable to Louvre — highly rated\n" +
            "- Hôtel des Arts Montmartre (★★★): €120/night, charming neighbourhood\n" +
            "- InterContinental Paris Le Grand (★★★★★): €420/night, near Opéra\n" +
            "Recommendation: Le Marais Boutique balances location and value for art-focused trip.",

        "ActivitySubAgent",
            "🎨 **Activities & Attractions**\n" +
            "Day 1: Louvre Museum (pre-book, 3h), Tuileries Garden picnic lunch\n" +
            "Day 2: Musée d'Orsay (Impressionists), Seine River cruise at sunset\n" +
            "Day 3: Versailles Palace day trip (book early entry)\n" +
            "Day 4: Centre Pompidou modern art, Le Marais neighbourhood walk\n" +
            "Day 5: Departure — morning at Montmartre & Sacré-Cœur",

        "WeatherSubAgent",
            "🌤️ **Weather & Packing — Paris June**\n" +
            "Average: 22°C (72°F) days, 14°C (57°F) evenings. Low rain probability.\n" +
            "Pack: light layers, compact umbrella, comfortable walking shoes (10k+ steps/day)\n" +
            "UV index moderate — sunscreen recommended for outdoor days.",

        "RestaurantSubAgent",
            "🍽️ **Dining Recommendations**\n" +
            "Fine Dining: Le Jules Verne (Eiffel Tower) — book 3 weeks ahead, €120/person\n" +
            "Brasserie: Brasserie Lipp (St-Germain) — classic French, €45/person\n" +
            "Bistro: Café de Flore for lunch, Montmartre crêperies for quick bites\n" +
            "Market: Marché d'Aligre Sunday morning — fresh produce & cheese tasting",

        "TravelPlanningSkill",
            "🗺️ **5-Day Paris Itinerary — June 15-20, 2026**\n\n" +
            "**Day 1 (Jun 15):** Arrive CDG 11:40. Check in Le Marais Boutique. " +
            "Afternoon: Louvre west wing. Evening: Seine stroll, dinner at Brasserie Lipp.\n\n" +
            "**Day 2 (Jun 16):** Musée d'Orsay (9am, beat crowds). " +
            "Lunch: Café de Flore. Sunset: Seine river cruise. " +
            "Dinner: neighbourhood bistro in Le Marais.\n\n" +
            "**Day 3 (Jun 17):** Full day Versailles (8:30am entry). " +
            "Gardens picnic lunch. Return by 6pm. Casual dinner.\n\n" +
            "**Day 4 (Jun 18):** Centre Pompidou (modern art). " +
            "Le Marais walking tour + galleries. " +
            "Special dinner: Le Jules Verne (pre-booked).\n\n" +
            "**Day 5 (Jun 19):** Montmartre & Sacré-Cœur morning. " +
            "Marché d'Aligre market. Afternoon: pack + last café. " +
            "Depart Jun 20 morning.\n\n" +
            "**Budget summary:** Flights ~$960, Hotel ~€900, Activities ~€200, Dining ~€300 → ~$2,600 total (under $4,000 budget ✅)",

        "CurrencySubAgent",
            "💱 **Currency & Payment Guide**\n" +
            "Local currency: Euro (€). Current rate: ~1 USD = €0.92 (check xe.com day-of).\n\n" +
            "**Best payment methods:**\n" +
            "- Visa/Mastercard widely accepted; contactless preferred at most venues\n" +
            "- Avoid dynamic currency conversion (DCC) — always pay in local currency\n" +
            "- Amex less accepted at smaller bistros and markets\n\n" +
            "**Cash & ATMs:**\n" +
            "- Withdraw €200-300 on arrival for markets, taxis, tips\n" +
            "- Use bank ATMs (BNP Paribas, Société Générale) — avoid airport exchange bureaux\n" +
            "- Charles de Gaulle Airport: 3-5% markup at exchange desks — skip it\n\n" +
            "**Tipping culture:**\n" +
            "- Service charge (15%) usually included in restaurant bills\n" +
            "- Leave €1-2/drink at cafés, round up taxi fares\n" +
            "- Hotel housekeeping: €2-3/day\n\n" +
            "**Savings tip:** Revolut or Wise card eliminates foreign transaction fees (saves ~3%).",

        "InsuranceSubAgent",
            "🛡️ **Travel Insurance Recommendations**\n\n" +
            "**Recommended coverage for a 5-night EU trip:**\n" +
            "- Medical & emergency evacuation: minimum €1,000,000 (EU EHIC card reduces urgency but doesn't replace full cover)\n" +
            "- Trip cancellation/interruption: 100% of non-refundable costs (~$1,200 for flights + hotel)\n" +
            "- Baggage & personal effects: $2,000 — particularly for electronics\n" +
            "- Travel delay: €100/day after 4-hour delay\n\n" +
            "**Estimated premium range:**\n" +
            "- Basic plan: $18-25/person for 5 nights\n" +
            "- Comprehensive: $35-55/person — advisable given flight costs\n\n" +
            "**Recommended providers:** World Nomads, Allianz Travel, AXA Schengen\n\n" +
            "**Destination notes:**\n" +
            "- France: generally safe, low medical risk for EU/US travelers\n" +
            "- Pickpocketing risk in tourist zones (Eiffel Tower, Metro Line 1) — bag cover worth it\n" +
            "- COVID-era policies: confirm \"cancel for any reason\" add-on if concerned\n\n" +
            "**Verdict:** Comprehensive cover recommended — total trip cost justifies the ~$90 premium for 2 travelers.",

        "BudgetPlanningSkill",
            "💰 **Complete Budget Breakdown — Paris, 5 Nights, 2 Travelers**\n\n" +
            "| Category | Estimate (USD) |\n" +
            "|---|---|\n" +
            "| Flights (2 × round-trip) | $960 |\n" +
            "| Accommodation (5 nights, Hotel Le Marais) | $980 |\n" +
            "| Activities & Museums | $220 |\n" +
            "| Dining (mix fine + casual) | $310 |\n" +
            "| Local transport (Metro + 1 taxi) | $60 |\n" +
            "| Travel Insurance (2 persons, comprehensive) | $90 |\n" +
            "| **Subtotal** | **$2,620** |\n" +
            "| Contingency (10%) | $262 |\n" +
            "| **Total Estimate** | **$2,882** |\n\n" +
            "✅ Within declared budget of $4,000 — **$1,118 headroom**\n\n" +
            "**Top 5 money-saving tips for Paris:**\n" +
            "1. Buy a Navigo Week pass (€30) for unlimited Metro/RER — cheaper than per-ride tickets\n" +
            "2. Book Louvre, Versailles, Musée d'Orsay tickets online 2-3 weeks ahead (skip queues + avoid sold-out days)\n" +
            "3. Lunch at brasseries instead of dinner — same menu, 30-40% lower price\n" +
            "4. Paris Museum Pass (€52, 2-day) covers Louvre + Orsay + 50+ museums\n" +
            "5. Book flights Tuesday/Wednesday — typically 15-20% cheaper than Friday departures\n\n" +
            "**Best booking timeline:**\n" +
            "- Flights: 6-8 weeks out for best fares\n" +
            "- Hotel: 4-6 weeks out (Paris fills up for June)\n" +
            "- Versailles / Jules Verne dinner: book immediately — sell out weeks ahead"
    );

    public Mono<AgentResponse> sendRequest(AgentRequest request) {
        if (mockResponses) {
            return buildMockResponse(request);
        }

        log.debug("Sending request to LiteLLM: model={}, user={}", request.getModel(), request.getUser());

        WebClient client = webClientBuilder
                .baseUrl(config.getBaseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + config.getApiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();

        return client.post()
                .uri("/v1/chat/completions")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(AgentResponse.class)
                .timeout(Duration.ofMillis(config.getTimeout()))
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(2))
                        .maxBackoff(Duration.ofSeconds(10))
                        .filter(err -> err instanceof WebClientResponseException ex
                                && ex.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS)
                        .doBeforeRetry(signal -> log.warn("Rate limited (429), retry #{} for model={}",
                                signal.totalRetries() + 1, request.getModel())))
                .doOnSuccess(response -> log.debug("Received response: id={}, tokens={}",
                        response.getId(), response.getUsage().getTotalTokens()))
                .doOnError(error -> log.error("Error calling LiteLLM: {}", error.getMessage()));
    }

    private Mono<AgentResponse> buildMockResponse(AgentRequest request) {
        String agentName = request.getMetadata() != null
                ? (String) request.getMetadata().getOrDefault("agent", "Unknown") : "Unknown";
        String content = MOCK_CONTENT.getOrDefault(agentName,
                "Travel information for " + agentName + " — mock response for demo.");

        log.info("[MOCK] Returning demo response for agent={} model={}", agentName, request.getModel());

        AgentResponse response = AgentResponse.builder()
                .id("mock-" + UUID.randomUUID())
                .object("chat.completion")
                .created(System.currentTimeMillis() / 1000)
                .model(request.getModel())
                .choices(List.of(AgentResponse.Choice.builder()
                        .index(0)
                        .message(AgentResponse.Message.builder()
                                .role("assistant")
                                .content(content)
                                .build())
                        .finishReason("stop")
                        .build()))
                .usage(AgentResponse.Usage.builder()
                        .promptTokens(320)
                        .completionTokens(180)
                        .totalTokens(500)
                        .build())
                .build();

        return Mono.just(response).delayElement(Duration.ofMillis(600));
    }
}
