package com.promptforge.studio.evaluation.dto;

import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.execution.entity.TokenSource;
import java.math.BigDecimal;
import java.time.Instant;

public record EvaluationResponse(
        Long id,
        Long comparisonId,
        Long targetExecutionId,
        Long judgeExecutionId,
        EvaluationMode evaluationMode,
        String rubricName,
        int correctnessScore,
        int completenessScore,
        int adherenceScore,
        int clarityScore,
        BigDecimal overallScore,
        String strengths,
        String weaknesses,
        String improvementSuggestions,
        String evaluatorModel,
        Integer judgeTokens,
        TokenSource judgeTokenSource,
        BigDecimal judgeEstimatedCostUsd,
        Instant createdAt
) {
}
