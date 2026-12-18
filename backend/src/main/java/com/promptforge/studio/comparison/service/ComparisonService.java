package com.promptforge.studio.comparison.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.exception.BadRequestException;
import com.promptforge.studio.common.exception.ResourceNotFoundException;
import com.promptforge.studio.comparison.dto.ComparePromptsRequest;
import com.promptforge.studio.comparison.dto.ComparisonResponse;
import com.promptforge.studio.comparison.dto.SelectWinnerRequest;
import com.promptforge.studio.comparison.entity.ComparisonStatus;
import com.promptforge.studio.comparison.entity.PromptComparison;
import com.promptforge.studio.comparison.repository.PromptComparisonRepository;
import com.promptforge.studio.evaluation.dto.EvaluationResponse;
import com.promptforge.studio.evaluation.entity.PromptEvaluation;
import com.promptforge.studio.evaluation.repository.PromptEvaluationRepository;
import com.promptforge.studio.evaluation.service.EvaluationService;
import com.promptforge.studio.evaluation.service.RubricScoringCalculator;
import com.promptforge.studio.evaluation.service.RubricScoringCalculator.WinnerDecision;
import com.promptforge.studio.execution.dto.RunPromptRequest;
import com.promptforge.studio.execution.entity.ExecutionPurpose;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.LlmExecution;
import com.promptforge.studio.execution.service.ExecutionService;
import com.promptforge.studio.prompt.entity.PromptVersion;
import com.promptforge.studio.prompt.service.PromptService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComparisonService {

    private final PromptService promptService;
    private final ExecutionService executionService;
    private final EvaluationService evaluationService;
    private final RubricScoringCalculator scoringCalculator;
    private final PromptComparisonRepository comparisonRepository;
    private final PromptEvaluationRepository evaluationRepository;
    private final ObjectMapper objectMapper;

    public ComparisonService(
            PromptService promptService,
            ExecutionService executionService,
            EvaluationService evaluationService,
            RubricScoringCalculator scoringCalculator,
            PromptComparisonRepository comparisonRepository,
            PromptEvaluationRepository evaluationRepository,
            ObjectMapper objectMapper
    ) {
        this.promptService = promptService;
        this.executionService = executionService;
        this.evaluationService = evaluationService;
        this.scoringCalculator = scoringCalculator;
        this.comparisonRepository = comparisonRepository;
        this.evaluationRepository = evaluationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ComparisonResponse runComparison(ComparePromptsRequest request) {
        PromptVersion versionA = promptService.findVersionByIdOrThrow(request.versionAId());
        PromptVersion versionB = promptService.findVersionByIdOrThrow(request.versionBId());

        String effectiveModelA = resolveSideModelOverride(request.sharedModelOverride(), request.modelAOverride());
        String effectiveModelB = resolveSideModelOverride(request.sharedModelOverride(), request.modelBOverride());

        if (Objects.equals(versionA.getId(), versionB.getId())
                && isSameModelOverride(effectiveModelA, effectiveModelB)) {
            throw new BadRequestException(
                    "Select two different prompt versions or override at least one side's model to compare."
            );
        }

        Map<String, String> variables = request.variables() != null ? request.variables() : Map.of();
        String taskInput = request.taskInput() != null && !request.taskInput().isBlank()
                ? request.taskInput().trim()
                : null;

        RunPromptRequest reqA = new RunPromptRequest(
                variables,
                taskInput,
                effectiveModelA,
                request.temperatureOverride(),
                request.maxTokensOverride(),
                request.simulateMissingUsageA()
        );
        RunPromptRequest reqB = new RunPromptRequest(
                variables,
                taskInput,
                effectiveModelB,
                request.temperatureOverride(),
                request.maxTokensOverride(),
                request.simulateMissingUsageB()
        );

        LlmExecution execA = executionService.executePromptVersion(
                versionA, ExecutionPurpose.COMPARISON, reqA, false
        );
        LlmExecution execB = executionService.executePromptVersion(
                versionB, ExecutionPurpose.COMPARISON, reqB, false
        );

        boolean aOk = execA.getStatus() == ExecutionStatus.SUCCESS;
        boolean bOk = execB.getStatus() == ExecutionStatus.SUCCESS;

        ComparisonStatus status;
        if (aOk && bOk) {
            status = ComparisonStatus.COMPLETED;
        } else if (aOk || bOk) {
            status = ComparisonStatus.PARTIAL_FAILURE;
        } else {
            status = ComparisonStatus.FAILED;
        }

        String resolvedTitle = (request.title() != null && !request.title().isBlank())
                ? request.title().trim()
                : buildDefaultTitle(versionA, versionB);

        PromptComparison comparison = new PromptComparison();
        comparison.setTitle(resolvedTitle);
        comparison.setTaskInput(taskInput);
        comparison.setVariablesJson(serializeVariables(variables));
        comparison.setVersionA(versionA);
        comparison.setVersionB(versionB);
        comparison.setPromptATitle(versionA.getPrompt().getTitle());
        comparison.setVersionANumber(versionA.getVersionNumber());
        comparison.setPromptBTitle(versionB.getPrompt().getTitle());
        comparison.setVersionBNumber(versionB.getVersionNumber());
        comparison.setExecutionA(execA);
        comparison.setExecutionB(execB);
        comparison.setStatus(status);
        comparison = comparisonRepository.save(comparison);

        boolean shouldEvaluate = request.autoEvaluate() == null || request.autoEvaluate();
        PromptEvaluation evalA = null;
        PromptEvaluation evalB = null;
        if (shouldEvaluate) {
            if (aOk) {
                evalA = evaluationService.evaluateAndPersist(execA, comparison, null);
            }
            if (bOk) {
                evalB = evaluationService.evaluateAndPersist(execB, comparison, null);
            }
            WinnerDecision decision = scoringCalculator.determineWinner(
                    evalA, evalB, execA.getStatus(), execB.getStatus()
            );
            comparison.setWinnerSide(decision.winnerSide());
            comparison.setWinnerReason(decision.reason());
            comparison = comparisonRepository.save(comparison);
        } else if (aOk != bOk) {
            WinnerDecision partialDecision = scoringCalculator.determineWinner(
                    null, null, execA.getStatus(), execB.getStatus()
            );
            comparison.setWinnerSide(partialDecision.winnerSide());
            comparison.setWinnerReason(partialDecision.reason());
            comparison = comparisonRepository.save(comparison);
        }

        return toResponse(comparison, evalA, evalB);
    }

    @Transactional
    public ComparisonResponse evaluateComparison(Long comparisonId, String judgeModelOverride) {
        PromptComparison comparison = comparisonRepository.findDetailedById(comparisonId)
                .orElseThrow(() -> new ResourceNotFoundException("Comparison not found with id: " + comparisonId));

        LlmExecution execA = comparison.getExecutionA();
        LlmExecution execB = comparison.getExecutionB();

        PromptEvaluation evalA = execA.getStatus() == ExecutionStatus.SUCCESS
                ? evaluationService.evaluateAndPersist(execA, comparison, judgeModelOverride)
                : null;
        PromptEvaluation evalB = execB.getStatus() == ExecutionStatus.SUCCESS
                ? evaluationService.evaluateAndPersist(execB, comparison, judgeModelOverride)
                : null;

        WinnerDecision decision = scoringCalculator.determineWinner(
                evalA, evalB, execA.getStatus(), execB.getStatus()
        );
        comparison.setWinnerSide(decision.winnerSide());
        comparison.setWinnerReason(decision.reason());
        comparisonRepository.save(comparison);

        return toResponse(comparison, evalA, evalB);
    }

    @Transactional
    public ComparisonResponse selectWinner(Long comparisonId, SelectWinnerRequest request) {
        PromptComparison comparison = comparisonRepository.findDetailedById(comparisonId)
                .orElseThrow(() -> new ResourceNotFoundException("Comparison not found with id: " + comparisonId));

        comparison.setWinnerSide(request.winnerSide());
        comparison.setWinnerReason(
                request.winnerReason() != null && !request.winnerReason().isBlank()
                        ? request.winnerReason().trim()
                        : "Selected manually by user."
        );
        comparison = comparisonRepository.save(comparison);

        Map<Long, PromptEvaluation> latestEvalByExec = loadLatestEvaluationsByExecution(List.of(comparisonId));
        return toResponse(
                comparison,
                latestEvalByExec.get(comparison.getExecutionA().getId()),
                latestEvalByExec.get(comparison.getExecutionB().getId())
        );
    }

    @Transactional(readOnly = true)
    public List<ComparisonResponse> listComparisons(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        List<PromptComparison> comparisons = comparisonRepository.findAllDetailed(PageRequest.of(0, safeLimit));
        if (comparisons.isEmpty()) {
            return List.of();
        }
        List<Long> comparisonIds = comparisons.stream().map(PromptComparison::getId).toList();
        Map<Long, PromptEvaluation> latestEvalByExec = loadLatestEvaluationsByExecution(comparisonIds);
        return comparisons.stream()
                .map(c -> toResponse(
                        c,
                        latestEvalByExec.get(c.getExecutionA().getId()),
                        latestEvalByExec.get(c.getExecutionB().getId())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public ComparisonResponse getComparison(Long id) {
        PromptComparison comparison = comparisonRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Comparison not found with id: " + id));
        Map<Long, PromptEvaluation> latestEvalByExec = loadLatestEvaluationsByExecution(List.of(id));
        return toResponse(
                comparison,
                latestEvalByExec.get(comparison.getExecutionA().getId()),
                latestEvalByExec.get(comparison.getExecutionB().getId())
        );
    }

    private Map<Long, PromptEvaluation> loadLatestEvaluationsByExecution(List<Long> comparisonIds) {
        List<PromptEvaluation> evals = evaluationRepository.findDetailedByComparisonIds(comparisonIds);
        Map<Long, PromptEvaluation> byExecution = new LinkedHashMap<>();
        for (PromptEvaluation ev : evals) {
            byExecution.putIfAbsent(ev.getTargetExecution().getId(), ev);
        }
        return byExecution;
    }

    public ComparisonResponse toResponse(
            PromptComparison c,
            PromptEvaluation evalA,
            PromptEvaluation evalB
    ) {
        EvaluationResponse evalAResp = evaluationService.toResponse(evalA);
        EvaluationResponse evalBResp = evaluationService.toResponse(evalB);
        return new ComparisonResponse(
                c.getId(),
                c.getTitle(),
                c.getTaskInput(),
                deserializeVariables(c.getVariablesJson()),
                c.getStatus(),
                c.getVersionA() != null ? c.getVersionA().getId() : null,
                c.getPromptATitle(),
                c.getVersionANumber(),
                c.getVersionB() != null ? c.getVersionB().getId() : null,
                c.getPromptBTitle(),
                c.getVersionBNumber(),
                executionService.toResponse(c.getExecutionA()),
                executionService.toResponse(c.getExecutionB()),
                evalAResp,
                evalBResp,
                c.getWinnerSide(),
                c.getWinnerReason(),
                c.getCreatedAt()
        );
    }

    private String resolveSideModelOverride(String sharedOverride, String sideOverride) {
        if (sharedOverride != null && !sharedOverride.isBlank()) {
            return sharedOverride.trim();
        }
        return sideOverride != null && !sideOverride.isBlank() ? sideOverride.trim() : null;
    }

    private boolean isSameModelOverride(String a, String b) {
        String normA = a == null ? "" : a.trim();
        String normB = b == null ? "" : b.trim();
        return normA.equals(normB);
    }

    private String buildDefaultTitle(PromptVersion a, PromptVersion b) {
        String label = a.getPrompt().getTitle() + " v" + a.getVersionNumber()
                + " vs "
                + b.getPrompt().getTitle() + " v" + b.getVersionNumber();
        return label.length() <= 150 ? label : label.substring(0, 147) + "...";
    }

    private String serializeVariables(Map<String, String> variables) {
        if (variables == null || variables.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(variables);
        } catch (Exception ex) {
            return null;
        }
    }

    private Map<String, String> deserializeVariables(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
        } catch (Exception ex) {
            return Map.of();
        }
    }
}
