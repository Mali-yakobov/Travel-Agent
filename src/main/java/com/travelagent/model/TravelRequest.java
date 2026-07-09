package com.travelagent.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TravelRequest {

    @NotBlank(message = "userId is required")
    @Size(max = 64, message = "userId must be 64 characters or fewer")
    @Pattern(regexp = "^[a-zA-Z0-9_\\-]+$", message = "userId may only contain letters, digits, hyphens, and underscores")
    private String userId;

    @NotBlank(message = "destination is required")
    @Size(min = 2, max = 120, message = "destination must be between 2 and 120 characters")
    // Allows Unicode letters, spaces, commas, apostrophes, hyphens, parentheses — rejects backticks, angle brackets, etc.
    @Pattern(regexp = "^[\\p{L}\\p{M}\\s,.'\\-()]+$", message = "destination contains invalid characters")
    private String destination;

    @NotNull(message = "startDate is required")
    private LocalDate startDate;

    @NotNull(message = "endDate is required")
    private LocalDate endDate;

    @Size(max = 50, message = "budget must be 50 characters or fewer")
    @Pattern(regexp = "^[\\p{L}\\p{M}\\d\\s$€£¥,.]+$", message = "budget contains invalid characters")
    private String budget;

    @Size(max = 500, message = "preferences must be 500 characters or fewer")
    private String preferences;

    @Min(value = 1, message = "travelers must be at least 1")
    @Max(value = 20, message = "travelers must be 20 or fewer")
    private int travelers;
}
