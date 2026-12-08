package com.promptforge.studio.execution.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record RunPromptRequest(
        Map<String, String> variables,

        String taskInput,

        @Size(max = 80, message = "Model override must be at most 80 characters")
        String modelOverride,

        @DecimalMin(value = "0.0", message = "Temperature must be >= 0.0")
        @DecimalMax(value = "2.0", message = "Temperature must be <= 2.0")
        Double temperatureOverride,

        @Min(value = 64, message = "Max tokens must be >= 64")
        @Max(value = 32000, message = "Max tokens must be <= 32000")
        Integer maxTokensOverride,

        Boolean simulateMissingUsage
) {
}
