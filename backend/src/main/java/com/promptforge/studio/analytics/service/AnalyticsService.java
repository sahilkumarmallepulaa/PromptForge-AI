package com.promptforge.studio.analytics.service;

import com.promptforge.studio.analytics.dto.AnalyticsOverviewResponse;
import com.promptforge.studio.analytics.dto.AnalyticsOverviewResponse.ModelUsageItem;
import com.promptforge.studio.analytics.dto.AnalyticsOverviewResponse.PromptComparisonPerformanceItem;
import com.promptforge.studio.comparison.dto.ComparisonResponse;
import com.promptforge.studio.comparison.entity.WinnerSide;
import com.promptforge.studio.comparison.repository.PromptComparisonRepository;
import com.promptforge.studio.comparison.service.ComparisonService;
import com.promptforge.studio.evaluation.dto.EvaluationResponse;
import com.promptforge.studio.evaluation.repository.PromptEvaluationRepository;
import com.promptforge.studio.execution.dto.ExecutionResponse;
import com.promptforge.studio.execution.repository.LlmExecutionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private final LlmExecutionRepository executionRepository;
    private final PromptComparisonRepository comparisonRepository;
    private final PromptEvaluationRepository evaluationRepository;
    private final ComparisonService comparisonService;

    public AnalyticsService(
            LlmExecutionRepository executionRepository,
            PromptComparisonRepository comparisonRepository,
            PromptEvaluationRepository evaluationRepository,
            ComparisonService comparisonService
    ) {
        this.executionRepository = executionRepository;
        this.comparisonRepository = comparisonRepository;
        this.evaluationRepository = evaluationRepository;
        this.comparisonService = comparisonService;
    }

    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getOverview(int comparisonLimit) {
        Object[] execAgg = firstRow(executionRepository.fetchExecutionAggregates(), 10);
        long totalExecutions = toLong(execAgg[0]);
        long successfulExecutions = toLong(execAgg[1]);
        long failedExecutions = toLong(execAgg[2]);
        long actualExecutionCount = toLong(execAgg[3]);
        long estimatedExecutionCount = toLong(execAgg[4]);
        long actualInputTokens = toLong(execAgg[5]);
        long actualOutputTokens = toLong(execAgg[6]);
        long estimatedInputTokens = toLong(execAgg[7]);
        long estimatedOutputTokens = toLong(execAgg[8]);
        BigDecimal totalEstimatedCostUsd = toBigDecimal(execAgg[9], 6);

        Object[] compAgg = firstRow(comparisonRepository.fetchComparisonCounts(), 3);
        long totalComparisons = toLong(compAgg[0]);
        long completedComparisons = toLong(compAgg[1]);
        long partialFailureComparisons = toLong(compAgg[2]);

        Object[] evalAgg = firstRow(evaluationRepository.fetchEvaluationAggregates(), 4);
        long totalEvaluations = toLong(evalAgg[0]);
        BigDecimal averageEvaluationScore = totalEvaluations > 0
                ? toBigDecimal(evalAgg[1], 2)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        long aiJudgeEvaluations = toLong(evalAgg[2]);
        long deterministicRuleEvaluations = toLong(evalAgg[3]);

        List<ModelUsageItem> modelBreakdown = executionRepository.fetchModelAggregates()
                .stream()
                .map(row -> new ModelUsageItem(
                        String.valueOf(row[0]),
                        toLong(row[1]),
                        toLong(row[2]),
                        toLong(row[3]),
                        toBigDecimal(row[4], 6)
                ))
                .toList();

        List<ComparisonResponse> allComparisons = comparisonService.listComparisons(100);
        List<PromptComparisonPerformanceItem> promptPerformance = computePromptPerformance(allComparisons);

        int safeLimit = Math.min(Math.max(comparisonLimit, 1), 100);
        List<ComparisonResponse> recentComparisons = allComparisons.size() > safeLimit
                ? allComparisons.subList(0, safeLimit)
                : allComparisons;

        return new AnalyticsOverviewResponse(
                totalExecutions,
                successfulExecutions,
                failedExecutions,
                totalComparisons,
                completedComparisons,
                partialFailureComparisons,
                totalEvaluations,
                aiJudgeEvaluations,
                deterministicRuleEvaluations,
                averageEvaluationScore,
                actualExecutionCount,
                actualInputTokens,
                actualOutputTokens,
                actualInputTokens + actualOutputTokens,
                estimatedExecutionCount,
                estimatedInputTokens,
                estimatedOutputTokens,
                estimatedInputTokens + estimatedOutputTokens,
                totalEstimatedCostUsd,
                modelBreakdown,
                promptPerformance,
                recentComparisons
        );
    }

    private List<PromptComparisonPerformanceItem> computePromptPerformance(List<ComparisonResponse> comparisons) {
        Map<String, MutableStats> byPrompt = new LinkedHashMap<>();

        for (ComparisonResponse comp : comparisons) {
            recordSide(
                    byPrompt,
                    comp.promptATitle(),
                    comp.executionA(),
                    comp.evaluationA(),
                    comp.winnerSide() == WinnerSide.SIDE_A,
                    comp.winnerSide() == WinnerSide.SIDE_B,
                    comp.winnerSide() == WinnerSide.TIE
            );
            recordSide(
                    byPrompt,
                    comp.promptBTitle(),
                    comp.executionB(),
                    comp.evaluationB(),
                    comp.winnerSide() == WinnerSide.SIDE_B,
                    comp.winnerSide() == WinnerSide.SIDE_A,
                    comp.winnerSide() == WinnerSide.TIE
            );
        }

        List<PromptComparisonPerformanceItem> items = new ArrayList<>();
        for (MutableStats stats : byPrompt.values()) {
            BigDecimal avgScore = stats.scoreCount > 0
                    ? stats.scoreSum.divide(BigDecimal.valueOf(stats.scoreCount), 2, RoundingMode.HALF_UP)
                    : null;
            long avgTokens = stats.appearances > 0
                    ? Math.round((double) stats.tokenSum / stats.appearances)
                    : 0;
            BigDecimal avgCost = stats.appearances > 0
                    ? stats.costSum.divide(BigDecimal.valueOf(stats.appearances), 6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
            int avgLatency = stats.latencyCount > 0
                    ? (int) Math.round((double) stats.latencySum / stats.latencyCount)
                    : 0;

            items.add(new PromptComparisonPerformanceItem(
                    stats.promptTitle,
                    stats.appearances,
                    stats.wins,
                    stats.losses,
                    stats.ties,
                    avgScore,
                    avgTokens,
                    avgCost,
                    avgLatency
            ));
        }

        items.sort(Comparator
                .comparingLong(PromptComparisonPerformanceItem::wins).reversed()
                .thenComparing(PromptComparisonPerformanceItem::appearances, Comparator.reverseOrder())
                .thenComparing(PromptComparisonPerformanceItem::promptTitle));
        return items;
    }

    private void recordSide(
            Map<String, MutableStats> byPrompt,
            String promptTitle,
            ExecutionResponse execution,
            EvaluationResponse evaluation,
            boolean won,
            boolean lost,
            boolean tied
    ) {
        MutableStats stats = byPrompt.computeIfAbsent(promptTitle, MutableStats::new);
        stats.appearances++;
        if (won) stats.wins++;
        if (lost) stats.losses++;
        if (tied) stats.ties++;
        if (execution != null) {
            stats.tokenSum += execution.effectiveInputTokens() + execution.effectiveOutputTokens();
            if (execution.estimatedCostUsd() != null) {
                stats.costSum = stats.costSum.add(execution.estimatedCostUsd());
            }
            if (execution.latencyMs() != null) {
                stats.latencySum += execution.latencyMs();
                stats.latencyCount++;
            }
        }
        if (evaluation != null && evaluation.overallScore() != null) {
            stats.scoreSum = stats.scoreSum.add(evaluation.overallScore());
            stats.scoreCount++;
        }
    }

    private Object[] firstRow(List<Object[]> rows, int size) {
        if (rows == null || rows.isEmpty() || rows.get(0) == null) {
            return new Object[size];
        }
        return rows.get(0);
    }

    private long toLong(Object val) {
        if (val == null) return 0L;
        return ((Number) val).longValue();
    }

    private BigDecimal toBigDecimal(Object val, int scale) {
        if (val == null) {
            return BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
        }
        if (val instanceof BigDecimal bd) {
            return bd.setScale(scale, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(((Number) val).doubleValue()).setScale(scale, RoundingMode.HALF_UP);
    }

    private static final class MutableStats {
        final String promptTitle;
        long appearances;
        long wins;
        long losses;
        long ties;
        BigDecimal scoreSum = BigDecimal.ZERO;
        long scoreCount;
        long tokenSum;
        BigDecimal costSum = BigDecimal.ZERO;
        long latencySum;
        long latencyCount;

        MutableStats(String promptTitle) {
            this.promptTitle = promptTitle;
        }
    }
}
