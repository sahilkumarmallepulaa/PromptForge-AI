package com.promptforge.studio.comparison.dto;

import com.promptforge.studio.comparison.entity.ComparisonStatus;
import com.promptforge.studio.comparison.entity.WinnerSide;
import com.promptforge.studio.evaluation.dto.EvaluationResponse;
import com.promptforge.studio.execution.dto.ExecutionResponse;
import java.time.Instant;
import java.util.Map;

public record ComparisonResponse(
        Long id,
        String title,
        String taskInput,
        Map<String, String> variables,
        ComparisonStatus status,
        Long versionAId,
        String promptATitle,
        int versionANumber,
        Long versionBId,
        String promptBTitle,
        int versionBNumber,
        ExecutionResponse executionA,
        ExecutionResponse executionB,
        EvaluationResponse evaluationA,
        EvaluationResponse evaluationB,
        WinnerSide winnerSide,
        String winnerReason,
        Instant createdAt
) {
}
