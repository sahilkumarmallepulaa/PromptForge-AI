package com.promptforge.studio.analytics.dto;

import com.promptforge.studio.comparison.dto.ComparisonResponse;
import java.math.BigDecimal;
import java.util.List;

public record AnalyticsOverviewResponse(
        long totalExecutions,
        long successfulExecutions,
        long failedExecutions,
        long totalComparisons,
        long completedComparisons,
        long partialFailureComparisons,
        long totalEvaluations,
        long aiJudgeEvaluations,
        long deterministicRuleEvaluations,
        BigDecimal averageEvaluationScore,
        long actualExecutionCount,
        long actualInputTokens,
        long actualOutputTokens,
        long actualTotalTokens,
        long estimatedExecutionCount,
        long estimatedInputTokens,
        long estimatedOutputTokens,
        long estimatedTotalTokens,
        BigDecimal totalEstimatedCostUsd,
        List<ModelUsageItem> modelBreakdown,
        List<PromptComparisonPerformanceItem> promptPerformance,
        List<ComparisonResponse> recentComparisons
) {
    public record ModelUsageItem(
            String modelName,
            long executions,
            long actualTokens,
            long estimatedTokens,
            BigDecimal estimatedCostUsd
    ) {
    }

    public record PromptComparisonPerformanceItem(
            String promptTitle,
            long appearances,
            long wins,
            long losses,
            long ties,
            BigDecimal averageScore,
            long averageTokensPerRun,
            BigDecimal averageCostUsd,
            int averageLatencyMs
    ) {
    }
}
