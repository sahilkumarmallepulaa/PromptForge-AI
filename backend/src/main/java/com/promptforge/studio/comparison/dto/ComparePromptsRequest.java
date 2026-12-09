package com.promptforge.studio.comparison.dto;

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

        Boolean autoEvaluate
) {
}
