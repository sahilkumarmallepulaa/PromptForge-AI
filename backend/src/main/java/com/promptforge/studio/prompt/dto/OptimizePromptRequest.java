package com.promptforge.studio.prompt.dto;

import com.promptforge.studio.prompt.entity.OptimizationObjective;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OptimizePromptRequest(
        @NotNull(message = "Optimization objective is required")
        OptimizationObjective objective,

        @Size(max = 500, message = "Additional instructions must be at most 500 characters")
        String additionalInstructions,

        @Size(max = 80, message = "Model override must be at most 80 characters")
        String modelOverride,

        Boolean simulateMissingUsage
) {
}
