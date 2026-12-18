package com.promptforge.studio.comparison.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record ComparePromptsRequest(
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @NotNull(message = "versionAId is required")
        Long versionAId,

        @NotNull(message = "versionBId is required")
        Long versionBId,

        String taskInput,

        Map<String, String> variables,

        @Size(max = 80, message = "Model override A must be at most 80 characters")
        String modelAOverride,

        @Size(max = 80, message = "Model override B must be at most 80 characters")
        String modelBOverride,

        Boolean simulateMissingUsageA,

        Boolean simulateMissingUsageB,

        Boolean autoEvaluate,

        @Size(max = 80, message = "Shared model override must be at most 80 characters")
        String sharedModelOverride,

        @DecimalMin(value = "0.0", message = "Temperature must be >= 0.0")
        @DecimalMax(value = "2.0", message = "Temperature must be <= 2.0")
        Double temperatureOverride,

        @Min(value = 64, message = "Max tokens must be >= 64")
        @Max(value = 32000, message = "Max tokens must be <= 32000")
        Integer maxTokensOverride
) {
}
