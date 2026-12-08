package com.promptforge.studio.execution.dto;

import com.promptforge.studio.execution.entity.ExecutionPurpose;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.TokenSource;
import java.math.BigDecimal;
import java.time.Instant;

public record ExecutionResponse(
        Long id,
        Long promptId,
        String promptTitle,
        Long promptVersionId,
        Integer versionNumber,
        ExecutionPurpose purpose,
        String provider,
        String modelName,
        String renderedSystemPrompt,
        String renderedUserPrompt,
        String responseText,
        int estimatedInputTokens,
        int estimatedOutputTokens,
        Integer actualInputTokens,
        Integer actualOutputTokens,
        TokenSource tokenSource,
        int effectiveInputTokens,
        int effectiveOutputTokens,
        BigDecimal estimatedCostUsd,
        Integer latencyMs,
        ExecutionStatus status,
        String errorMessage,
        Instant createdAt
) {
}
