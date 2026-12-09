package com.promptforge.studio.evaluation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EvaluateExecutionRequest(
        @NotNull(message = "targetExecutionId is required")
        Long targetExecutionId,

        @Size(max = 80, message = "Judge model must be at most 80 characters")
        String judgeModelOverride
) {
}
