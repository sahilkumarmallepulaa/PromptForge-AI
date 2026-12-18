package com.promptforge.studio.prompt.dto;

import com.promptforge.studio.execution.entity.TokenSource;
import com.promptforge.studio.prompt.entity.OptimizationObjective;
import java.math.BigDecimal;
import java.util.List;

public record OptimizePromptResponse(
        Long promptId,
        Long sourceVersionId,
        int sourceVersionNumber,
        OptimizationObjective objective,
        String optimizationMode,
        String provider,
        String modelName,
        String originalSystemPrompt,
        String originalUserTemplate,
        int originalEstimatedTokens,
        String optimizedSystemPrompt,
        String optimizedUserTemplate,
        int optimizedEstimatedTokens,
        List<String> detectedVariables,
        String rationale,
        String suggestedChangeNote,
        TokenSource tokenSource,
        int effectiveInputTokens,
        int effectiveOutputTokens,
        BigDecimal estimatedCostUsd,
        Integer latencyMs
) {
}
