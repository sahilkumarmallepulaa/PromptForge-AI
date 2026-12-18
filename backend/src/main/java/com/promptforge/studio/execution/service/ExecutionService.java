package com.promptforge.studio.execution.service;

import com.promptforge.studio.common.exception.LlmProviderException;
import com.promptforge.studio.common.exception.ResourceNotFoundException;
import com.promptforge.studio.execution.dto.ExecutionResponse;
import com.promptforge.studio.execution.dto.RunPromptRequest;
import com.promptforge.studio.execution.entity.ExecutionPurpose;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.LlmExecution;
import com.promptforge.studio.execution.entity.TokenSource;
import com.promptforge.studio.execution.repository.LlmExecutionRepository;
import com.promptforge.studio.llm.client.LlmClient;
import com.promptforge.studio.llm.client.LlmClientRouter;
import com.promptforge.studio.llm.dto.LlmRequest;
import com.promptforge.studio.llm.dto.LlmResponse;
import com.promptforge.studio.llm.pricing.PricingCalculator;
import com.promptforge.studio.llm.token.TokenEstimator;
import com.promptforge.studio.prompt.entity.PromptVersion;
import com.promptforge.studio.prompt.service.PromptService;
import com.promptforge.studio.prompt.service.PromptTemplateRenderer;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExecutionService {

    private final PromptService promptService;
    private final PromptTemplateRenderer templateRenderer;
    private final LlmClientRouter llmClientRouter;
    private final TokenEstimator tokenEstimator;
    private final PricingCalculator pricingCalculator;
    private final LlmExecutionRepository executionRepository;

    public ExecutionService(
            PromptService promptService,
            PromptTemplateRenderer templateRenderer,
            LlmClientRouter llmClientRouter,
            TokenEstimator tokenEstimator,
            PricingCalculator pricingCalculator,
            LlmExecutionRepository executionRepository
    ) {
        this.promptService = promptService;
        this.templateRenderer = templateRenderer;
        this.llmClientRouter = llmClientRouter;
        this.tokenEstimator = tokenEstimator;
        this.pricingCalculator = pricingCalculator;
        this.executionRepository = executionRepository;
    }

    @Transactional(noRollbackFor = LlmProviderException.class)
    public ExecutionResponse runPromptVersion(Long promptId, Long versionId, RunPromptRequest request) {
        PromptVersion version = promptService.findVersionOrThrow(promptId, versionId);
        LlmExecution execution = executePromptVersion(version, ExecutionPurpose.SINGLE_RUN, request, true);
        return toResponse(execution);
    }

    @Transactional(noRollbackFor = LlmProviderException.class)
    public LlmExecution executePromptVersion(
            PromptVersion version,
            ExecutionPurpose purpose,
            RunPromptRequest request,
            boolean throwOnProviderError
    ) {
        String modelName = (request != null && request.modelOverride() != null && !request.modelOverride().isBlank())
                ? request.modelOverride().trim()
                : version.getModelName();
        double temperature = (request != null && request.temperatureOverride() != null)
                ? request.temperatureOverride()
                : version.getTemperature().doubleValue();
        int maxTokens = (request != null && request.maxTokensOverride() != null)
                ? request.maxTokensOverride()
                : version.getMaxTokens();
        boolean simulateMissingUsage = request != null && Boolean.TRUE.equals(request.simulateMissingUsage());

        String renderedSystem = version.getSystemPrompt();
        String renderedUser = templateRenderer.render(
                version.getUserTemplate(),
                request != null ? request.variables() : null,
                request != null ? request.taskInput() : null
        );

        return executeRawPrompt(
                version,
                purpose,
                modelName,
                renderedSystem,
                renderedUser,
                temperature,
                maxTokens,
                simulateMissingUsage,
                throwOnProviderError
        );
    }

    @Transactional(noRollbackFor = LlmProviderException.class)
    public LlmExecution executeRawPrompt(
            PromptVersion version,
            ExecutionPurpose purpose,
            String modelName,
            String renderedSystem,
            String renderedUser,
            double temperature,
            int maxTokens,
            boolean simulateMissingUsage,
            boolean throwOnProviderError
    ) {
        int estimatedInput = tokenEstimator.estimateChatPromptTokens(renderedSystem, renderedUser);
        LlmClient client = llmClientRouter.activeClient();

        LlmExecution execution = new LlmExecution();
        execution.setPromptVersion(version);
        execution.setPurpose(purpose);
        execution.setProvider(client.providerId());
        execution.setModelName(modelName);
        execution.setRenderedSystemPrompt(renderedSystem);
        execution.setRenderedUserPrompt(renderedUser);
        execution.setEstimatedInputTokens(estimatedInput);

        LlmResponse response;
        try {
            response = client.generate(new LlmRequest(
                    modelName,
                    renderedSystem,
                    renderedUser,
                    temperature,
                    maxTokens,
                    simulateMissingUsage
            ));
        } catch (LlmProviderException ex) {
            recordFailure(execution, estimatedInput, ex.getMessage());
            if (throwOnProviderError) {
                throw ex;
            }
            return execution;
        } catch (RuntimeException ex) {
            String message = ex.getMessage() != null ? ex.getMessage() : "Execution failed";
            recordFailure(execution, estimatedInput, message);
            if (throwOnProviderError) {
                throw new LlmProviderException(HttpStatus.BAD_GATEWAY, client.providerId(), message);
            }
            return execution;
        }

        int estimatedOutput = tokenEstimator.estimateTokens(response.content());
        boolean hasActual = response.hasActualUsage();
        TokenSource tokenSource = hasActual ? TokenSource.ACTUAL : TokenSource.ESTIMATED;

        int effectiveInput = hasActual ? response.actualInputTokens() : estimatedInput;
        int effectiveOutput = hasActual ? response.actualOutputTokens() : estimatedOutput;
        BigDecimal estimatedCost = pricingCalculator.calculateEstimatedCostUsd(
                response.modelName(),
                effectiveInput,
                effectiveOutput
        );

        execution.setModelName(response.modelName());
        execution.setResponseText(response.content());
        execution.setEstimatedOutputTokens(estimatedOutput);
        execution.setActualInputTokens(response.actualInputTokens());
        execution.setActualOutputTokens(response.actualOutputTokens());
        execution.setTokenSource(tokenSource);
        execution.setEffectiveInputTokens(effectiveInput);
        execution.setEffectiveOutputTokens(effectiveOutput);
        execution.setEstimatedCostUsd(estimatedCost);
        execution.setLatencyMs(response.latencyMs());
        execution.setStatus(ExecutionStatus.SUCCESS);

        return executionRepository.save(execution);
    }

    private void recordFailure(LlmExecution execution, int estimatedInput, String message) {
        String safeMessage = (message == null || message.isBlank())
                ? "Execution failed"
                : (message.length() > 2000 ? message.substring(0, 1997) + "..." : message);
        execution.setEstimatedOutputTokens(0);
        execution.setTokenSource(TokenSource.ESTIMATED);
        execution.setEffectiveInputTokens(estimatedInput);
        execution.setEffectiveOutputTokens(0);
        execution.setEstimatedCostUsd(BigDecimal.ZERO);
        execution.setStatus(ExecutionStatus.FAILED);
        execution.setErrorMessage(safeMessage);
        executionRepository.save(execution);
    }

    @Transactional(readOnly = true)
    public List<ExecutionResponse> listRecentExecutions(Long promptId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        PageRequest pageable = PageRequest.of(0, safeLimit);
        List<LlmExecution> executions = promptId != null
                ? executionRepository.findRecentByPromptId(promptId, pageable)
                : executionRepository.findRecentAll(pageable);
        return executions.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ExecutionResponse getExecution(Long id) {
        LlmExecution execution = findExecutionOrThrow(id);
        return toResponse(execution);
    }

    @Transactional(readOnly = true)
    public LlmExecution findExecutionOrThrow(Long id) {
        return executionRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found with id: " + id));
    }

    public ExecutionResponse toResponse(LlmExecution execution) {
        PromptVersion pv = execution.getPromptVersion();
        return new ExecutionResponse(
                execution.getId(),
                pv != null && pv.getPrompt() != null ? pv.getPrompt().getId() : null,
                pv != null && pv.getPrompt() != null ? pv.getPrompt().getTitle() : null,
                pv != null ? pv.getId() : null,
                pv != null ? pv.getVersionNumber() : null,
                execution.getPurpose(),
                execution.getProvider(),
                execution.getModelName(),
                execution.getRenderedSystemPrompt(),
                execution.getRenderedUserPrompt(),
                execution.getResponseText(),
                execution.getEstimatedInputTokens(),
                execution.getEstimatedOutputTokens(),
                execution.getActualInputTokens(),
                execution.getActualOutputTokens(),
                execution.getTokenSource(),
                execution.getEffectiveInputTokens(),
                execution.getEffectiveOutputTokens(),
                execution.getEstimatedCostUsd(),
                execution.getLatencyMs(),
                execution.getStatus(),
                execution.getErrorMessage(),
                execution.getCreatedAt()
        );
    }
}
