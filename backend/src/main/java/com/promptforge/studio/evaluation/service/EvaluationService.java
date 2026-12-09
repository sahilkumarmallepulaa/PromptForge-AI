package com.promptforge.studio.evaluation.service;

import com.promptforge.studio.common.exception.ResourceNotFoundException;
import com.promptforge.studio.comparison.entity.PromptComparison;
import com.promptforge.studio.evaluation.dto.EvaluationResponse;
import com.promptforge.studio.evaluation.entity.PromptEvaluation;
import com.promptforge.studio.evaluation.repository.PromptEvaluationRepository;
import com.promptforge.studio.evaluation.service.ResponseEvaluator.EvaluationOutcome;
import com.promptforge.studio.execution.entity.LlmExecution;
import com.promptforge.studio.execution.service.ExecutionService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluationService {

    public static final String DEFAULT_RUBRIC_NAME = "SOFTWARE_DEV_STANDARD";

    private final PromptEvaluationRepository evaluationRepository;
    private final ExecutionService executionService;
    private final ResponseEvaluator responseEvaluator;
    private final RubricScoringCalculator scoringCalculator;

    public EvaluationService(
            PromptEvaluationRepository evaluationRepository,
            ExecutionService executionService,
            ResponseEvaluator responseEvaluator,
            RubricScoringCalculator scoringCalculator
    ) {
        this.evaluationRepository = evaluationRepository;
        this.executionService = executionService;
        this.responseEvaluator = responseEvaluator;
        this.scoringCalculator = scoringCalculator;
    }

    @Transactional
    public EvaluationResponse evaluateExecution(Long executionId, String judgeModelOverride) {
        LlmExecution target = executionService.findExecutionOrThrow(executionId);
        PromptEvaluation evaluation = evaluateAndPersist(target, null, judgeModelOverride);
        return toResponse(evaluation);
    }

    @Transactional
    public PromptEvaluation evaluateAndPersist(
            LlmExecution targetExecution,
            PromptComparison comparison,
            String judgeModelOverride
    ) {
        EvaluationOutcome outcome = responseEvaluator.evaluate(targetExecution, judgeModelOverride);
        BigDecimal overallScore = scoringCalculator.calculateWeightedScore(
                outcome.correctnessScore(),
                outcome.completenessScore(),
                outcome.adherenceScore(),
                outcome.clarityScore()
        );

        PromptEvaluation entity = new PromptEvaluation();
        entity.setComparison(comparison);
        entity.setTargetExecution(targetExecution);
        entity.setJudgeExecution(outcome.judgeExecution());
        entity.setEvaluationMode(outcome.evaluationMode());
        entity.setRubricName(DEFAULT_RUBRIC_NAME);
        entity.setCorrectnessScore(outcome.correctnessScore());
        entity.setCompletenessScore(outcome.completenessScore());
        entity.setAdherenceScore(outcome.adherenceScore());
        entity.setClarityScore(outcome.clarityScore());
        entity.setOverallScore(overallScore);
        entity.setStrengths(outcome.strengths());
        entity.setWeaknesses(outcome.weaknesses());
        entity.setImprovementSuggestions(outcome.improvementSuggestions());
        entity.setEvaluatorModel(outcome.evaluatorModel());
        entity.setRawJudgePayload(outcome.rawPayload());

        return evaluationRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<EvaluationResponse> listEvaluations(Long executionId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        return evaluationRepository.findRecentDetailed(executionId, PageRequest.of(0, safeLimit))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EvaluationResponse getEvaluation(Long id) {
        PromptEvaluation evaluation = evaluationRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation not found with id: " + id));
        return toResponse(evaluation);
    }

    public EvaluationResponse toResponse(PromptEvaluation ev) {
        if (ev == null) {
            return null;
        }
        LlmExecution judge = ev.getJudgeExecution();
        Integer judgeTokens = judge != null
                ? judge.getEffectiveInputTokens() + judge.getEffectiveOutputTokens()
                : null;

        return new EvaluationResponse(
                ev.getId(),
                ev.getComparison() != null ? ev.getComparison().getId() : null,
                ev.getTargetExecution().getId(),
                judge != null ? judge.getId() : null,
                ev.getEvaluationMode(),
                ev.getRubricName(),
                ev.getCorrectnessScore(),
                ev.getCompletenessScore(),
                ev.getAdherenceScore(),
                ev.getClarityScore(),
                ev.getOverallScore(),
                ev.getStrengths(),
                ev.getWeaknesses(),
                ev.getImprovementSuggestions(),
                ev.getEvaluatorModel(),
                judgeTokens,
                judge != null ? judge.getTokenSource() : null,
                judge != null ? judge.getEstimatedCostUsd() : null,
                ev.getCreatedAt()
        );
    }
}
