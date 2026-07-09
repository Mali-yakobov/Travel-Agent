package com.travelagent.controller;

import com.travelagent.agent.TravelAgent;
import com.travelagent.governance.InputSanitizer;
import com.travelagent.governance.SecurityEventTracker;
import com.travelagent.model.TravelRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/travel")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class TravelController {

    private final TravelAgent travelAgent;
    private final InputSanitizer inputSanitizer;
    private final SecurityEventTracker securityEventTracker;

    @PostMapping("/suggestions")
    public Mono<ResponseEntity<Object>> getTravelSuggestions(
            @Valid @RequestBody TravelRequest request) {

        // Sanitize free-text fields and block prompt injection before reaching any agent
        try {
            inputSanitizer.sanitize(request);
        } catch (InputSanitizer.PromptInjectionException ex) {
            log.warn("Prompt injection blocked for user={}: {}", request.getUserId(), ex.getMessage());
            securityEventTracker.record(
                    toTrackerType(ex.getEventType()),
                    request.getUserId(), ex.getField(), ex.getRawValue(), "/api/travel/suggestions");
            return Mono.just(blocked(ex.getMessage()));
        }

        log.info("Travel request: destination={}, user={}", request.getDestination(), request.getUserId());

        return travelAgent.plan(request)
                .<ResponseEntity<Object>>map(s -> ResponseEntity.ok(s))
                .onErrorResume(this::handleError);
    }

    private Mono<ResponseEntity<Object>> handleError(Throwable error) {
        if (error instanceof InputSanitizer.PromptInjectionException) {
            log.warn("Injection blocked downstream: {}", error.getMessage());
            return Mono.just(blocked(error.getMessage()));
        }
        log.error("Error processing travel request: {}", error.getMessage());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "processing_error");
        body.put("message", error.getMessage());
        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body));
    }

    private static ResponseEntity<Object> blocked(String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "invalid_input");
        body.put("message", message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Object> handleValidation(MethodArgumentNotValidException ex) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining(", "));
        log.warn("Validation failed: {}", details);
        // Record first offending field as a security event
        ex.getBindingResult().getFieldErrors().stream().findFirst().ifPresent(fe ->
                securityEventTracker.record(
                        SecurityEventTracker.EventType.VALIDATION_FAILURE,
                        null, fe.getField(),
                        fe.getRejectedValue() != null ? fe.getRejectedValue().toString() : "",
                        "POST /api/travel"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "validation_failed");
        body.put("fields", details);
        return ResponseEntity.badRequest().body(body);
    }

    private static SecurityEventTracker.EventType toTrackerType(InputSanitizer.EventType t) {
        return switch (t) {
            case SQL_INJECTION    -> SecurityEventTracker.EventType.SQL_INJECTION;
            case PROMPT_INJECTION -> SecurityEventTracker.EventType.PROMPT_INJECTION;
        };
    }

    @PostMapping("/budget")
    public Mono<ResponseEntity<Object>> getBudgetPlan(
            @Valid @RequestBody TravelRequest request) {

        try {
            inputSanitizer.sanitize(request);
        } catch (InputSanitizer.PromptInjectionException ex) {
            log.warn("Prompt injection blocked on budget endpoint for user={}: {}",
                    request.getUserId(), ex.getMessage());
            securityEventTracker.record(
                    toTrackerType(ex.getEventType()),
                    request.getUserId(), ex.getField(), ex.getRawValue(), "/api/travel/budget");
            return Mono.just(blocked(ex.getMessage()));
        }

        log.info("Budget request: destination={}, user={}", request.getDestination(), request.getUserId());

        return travelAgent.budget(request)
                .<ResponseEntity<Object>>map(s -> ResponseEntity.ok(s))
                .onErrorResume(this::handleError);
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Travel Agent System is running");
    }
}
