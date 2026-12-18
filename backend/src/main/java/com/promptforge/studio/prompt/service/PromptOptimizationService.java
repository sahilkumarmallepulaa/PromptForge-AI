package com.promptforge.studio.prompt.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.exception.LlmProviderException;
import com.promptforge.studio.common.util.LlmJsonSupport;
import com.promptforge.studio.execution.entity.ExecutionPurpose;
import com.promptforge.studio.execution.entity.LlmExecution;
import com.promptforge.studio.execution.entity.TokenSource;
import com.promptforge.studio.execution.service.ExecutionService;
import com.promptforge.studio.llm.client.LlmClient;
import com.promptforge.studio.llm.client.LlmClientRouter;
import com.promptforge.studio.llm.client.MockLlmClient;
import com.promptforge.studio.llm.client.OpenAiCompatibleLlmClient;
import com.promptforge.studio.llm.token.TokenEstimator;
import com.promptforge.studio.prompt.dto.OptimizePromptRequest;
import com.promptforge.studio.prompt.dto.OptimizePromptResponse;
import com.promptforge.studio.prompt.entity.OptimizationObjective;
import com.promptforge.studio.prompt.entity.PromptVersion;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromptOptimizationService {

    public static final String MODE_AI_OPTIMIZER = "AI_LLM_OPTIMIZER";
    public static final String MODE_MOCK_RULE_BASED = "MOCK_RULE_BASED";

    private static final String OPTIMIZER_SYSTEM_PROMPT = """
            You are a senior prompt engineering specialist for software engineering AI workflows.
            Improve the provided system prompt and user prompt template according to the target optimization objective.

            Mandatory rules:
            1. Preserve every {{variable}} placeholder name present in the original user template.
            2. Keep the original prompt's core intent and technical domain intact.
            3. Do not invent fake facts or reference tools the user did not supply.
            4. Return ONLY valid JSON with exact keys:
               {"optimizedSystemPrompt":string,"optimizedUserTemplate":string,"rationale":string,"suggestedChangeNote":string}
            """;

    private final PromptService promptService;
    private final PromptTemplateRenderer templateRenderer;
    private final TokenEstimator tokenEstimator;
    private final LlmClientRouter llmClientRouter;
    private final ExecutionService executionService;
    private final ObjectMapper objectMapper;

    public PromptOptimizationService(
            PromptService promptService,
            PromptTemplateRenderer templateRenderer,
            TokenEstimator tokenEstimator,
            LlmClientRouter llmClientRouter,
            ExecutionService executionService,
            ObjectMapper objectMapper
    ) {
        this.promptService = promptService;
        this.templateRenderer = templateRenderer;
        this.tokenEstimator = tokenEstimator;
        this.llmClientRouter = llmClientRouter;
        this.executionService = executionService;
        this.objectMapper = objectMapper;
    }

    @Transactional(noRollbackFor = LlmProviderException.class)
    public OptimizePromptResponse optimizeVersion(
            Long promptId,
            Long versionId,
            OptimizePromptRequest request
    ) {
        PromptVersion source = promptService.findVersionOrThrow(promptId, versionId);
        OptimizationObjective objective = request.objective();
        String originalSystem = source.getSystemPrompt();
        String originalTemplate = source.getUserTemplate();
        int originalTokens = tokenEstimator.estimateChatPromptTokens(originalSystem, originalTemplate);
        List<String> originalVariables = templateRenderer.extractVariables(originalTemplate);

        String targetModel = (request.modelOverride() != null && !request.modelOverride().isBlank())
                ? request.modelOverride().trim()
                : source.getModelName();

        LlmClient activeClient = llmClientRouter.activeClient();
        if (MockLlmClient.PROVIDER_ID.equals(activeClient.providerId())) {
            return buildMockOptimization(
                    promptId,
                    source,
                    objective,
                    targetModel,
                    request.additionalInstructions(),
                    originalSystem,
                    originalTemplate,
                    originalTokens,
                    originalVariables
            );
        }

        String userPrompt = buildOptimizerUserPrompt(
                source,
                objective,
                originalVariables,
                request.additionalInstructions()
        );

        LlmExecution optimizerExec = executionService.executeRawPrompt(
                null,
                ExecutionPurpose.OPTIMIZATION,
                targetModel,
                OPTIMIZER_SYSTEM_PROMPT,
                userPrompt,
                0.2,
                1600,
                Boolean.TRUE.equals(request.simulateMissingUsage()),
                true
        );

        ParsedOptimization parsed = parseAiOptimizerResponse(optimizerExec.getResponseText(), objective);
        List<String> missingVars = findMissingVariables(originalVariables, parsed.userTemplate());
        String rationale = parsed.rationale();
        if (!missingVars.isEmpty()) {
            String missingNotice = "Note: Original placeholder(s) "
                    + missingVars.stream().map(v -> "{{" + v + "}}").collect(Collectors.joining(", "))
                    + " were missing from AI output; verify variables before saving.";
            rationale = rationale + " " + missingNotice;
        }

        int optimizedTokens = tokenEstimator.estimateChatPromptTokens(
                parsed.systemPrompt(),
                parsed.userTemplate()
        );

        return new OptimizePromptResponse(
                promptId,
                source.getId(),
                source.getVersionNumber(),
                objective,
                MODE_AI_OPTIMIZER,
                optimizerExec.getProvider(),
                optimizerExec.getModelName(),
                originalSystem,
                originalTemplate,
                originalTokens,
                parsed.systemPrompt(),
                parsed.userTemplate(),
                optimizedTokens,
                templateRenderer.extractVariables(parsed.userTemplate()),
                rationale,
                parsed.suggestedChangeNote(),
                optimizerExec.getTokenSource(),
                optimizerExec.getEffectiveInputTokens(),
                optimizerExec.getEffectiveOutputTokens(),
                optimizerExec.getEstimatedCostUsd(),
                optimizerExec.getLatencyMs()
        );
    }

    private OptimizePromptResponse buildMockOptimization(
            Long promptId,
            PromptVersion source,
            OptimizationObjective objective,
            String targetModel,
            String additionalInstructions,
            String originalSystem,
            String originalTemplate,
            int originalTokens,
            List<String> originalVariables
    ) {
        String baseSystem = originalSystem != null && !originalSystem.isBlank()
                ? originalSystem.trim()
                : "You are a senior software engineer.";

        String optimizedSystem;
        String optimizedTemplate;
        String rationale;

        switch (objective) {
            case TOKEN_EFFICIENCY -> {
                optimizedSystem = condenseSystemPrompt(baseSystem);
                optimizedTemplate = condenseTemplate(originalTemplate);
                rationale = "Mock rule-based optimization condensed filler phrasing while preserving all template variables and core intent. Switch LLM_PROVIDER=openai-compatible for AI-generated rewrites.";
            }
            case CLARITY -> {
                optimizedSystem = baseSystem + " Be direct, organize findings under clear headings, and cite concrete code symbols.";
                optimizedTemplate = ensureSectionedTemplate(originalTemplate, "Provide a clear, structured response with concise reasoning.");
                rationale = "Mock rule-based optimization added explicit structural clarity guidance and scannable output cues while keeping all placeholders intact.";
            }
            case CORRECTNESS -> {
                optimizedSystem = baseSystem + " Verify technical accuracy, avoid inventing APIs, and state explicit assumptions when context is incomplete.";
                optimizedTemplate = ensureSectionedTemplate(originalTemplate, "Validate technical correctness, check error paths, and flag unsafe assumptions.");
                rationale = "Mock rule-based optimization added technical verification guardrails and anti-hallucination constraints.";
            }
            case COMPLETENESS -> {
                optimizedSystem = baseSystem + " Address happy paths, boundary inputs, null/error handling, and verification steps.";
                optimizedTemplate = ensureSectionedTemplate(originalTemplate, "Include edge cases, failure scenarios, and concrete verification checks.");
                rationale = "Mock rule-based optimization added explicit edge-case, boundary, and error-path coverage requirements.";
            }
            case INSTRUCTION_ADHERENCE -> {
                optimizedSystem = baseSystem + " Strictly follow every requirement, target stack constraint, and output format rule without adding unrelated commentary.";
                optimizedTemplate = ensureSectionedTemplate(originalTemplate, "Follow all constraints strictly and return output in a deterministic structured format.");
                rationale = "Mock rule-based optimization strengthened constraint adherence and formatting boundaries.";
            }
            default -> {
                optimizedSystem = baseSystem;
                optimizedTemplate = originalTemplate;
                rationale = "Mock rule-based optimization completed.";
            }
        }

        if (additionalInstructions != null && !additionalInstructions.isBlank()) {
            optimizedTemplate = optimizedTemplate + "\n\nAdditional guidance: " + additionalInstructions.trim();
        }

        int optimizedTokens = tokenEstimator.estimateChatPromptTokens(optimizedSystem, optimizedTemplate);
        int previewInputTokens = tokenEstimator.estimateChatPromptTokens(originalSystem, originalTemplate);
        int previewOutputTokens = tokenEstimator.estimateChatPromptTokens(optimizedSystem, optimizedTemplate);

        return new OptimizePromptResponse(
                promptId,
                source.getId(),
                source.getVersionNumber(),
                objective,
                MODE_MOCK_RULE_BASED,
                MockLlmClient.PROVIDER_ID,
                targetModel,
                originalSystem,
                originalTemplate,
                originalTokens,
                optimizedSystem,
                optimizedTemplate,
                optimizedTokens,
                templateRenderer.extractVariables(optimizedTemplate),
                rationale,
                "Optimized v" + source.getVersionNumber() + " for " + objective.getLabel(),
                TokenSource.ESTIMATED,
                previewInputTokens,
                previewOutputTokens,
                BigDecimal.ZERO,
                1
        );
    }

    private ParsedOptimization parseAiOptimizerResponse(String raw, OptimizationObjective objective) {
        if (raw == null || raw.isBlank()) {
            throw new LlmProviderException(
                    HttpStatus.BAD_GATEWAY,
                    OpenAiCompatibleLlmClient.PROVIDER_ID,
                    "AI optimizer returned an empty response."
            );
        }
        try {
            String cleaned = LlmJsonSupport.stripJsonFences(raw);
            JsonNode node = objectMapper.readTree(cleaned);
            if (!node.isObject()) {
                throw new IllegalStateException("Optimizer payload must be a JSON object.");
            }
            String systemPrompt = LlmJsonSupport.readTextOrArray(node.get("optimizedSystemPrompt"), "");
            String userTemplate = LlmJsonSupport.readTextOrArray(node.get("optimizedUserTemplate"), "");
            if (userTemplate.isBlank()) {
                throw new IllegalStateException("optimizedUserTemplate is required and cannot be blank.");
            }
            String rationale = LlmJsonSupport.readTextOrArray(
                    node.get("rationale"),
                    "Optimized for " + objective.getLabel() + "."
            );
            String changeNote = LlmJsonSupport.readTextOrArray(
                    node.get("suggestedChangeNote"),
                    "AI-optimized for " + objective.getLabel()
            );
            if (changeNote.length() > 255) {
                changeNote = changeNote.substring(0, 252) + "...";
            }
            return new ParsedOptimization(
                    systemPrompt.isBlank() ? null : systemPrompt,
                    userTemplate,
                    rationale,
                    changeNote
            );
        } catch (LlmProviderException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new LlmProviderException(
                    HttpStatus.BAD_GATEWAY,
                    OpenAiCompatibleLlmClient.PROVIDER_ID,
                    "AI optimizer returned invalid JSON: " + ex.getMessage()
            );
        }
    }

    private String buildOptimizerUserPrompt(
            PromptVersion source,
            OptimizationObjective objective,
            List<String> variables,
            String additionalInstructions
    ) {
        String varSummary = variables.isEmpty()
                ? "(none)"
                : variables.stream().map(v -> "{{" + v + "}}").collect(Collectors.joining(", "));
        String extra = (additionalInstructions != null && !additionalInstructions.isBlank())
                ? additionalInstructions.trim()
                : "(none)";

        return """
                Prompt Title: %s
                Category: %s
                Target Objective: %s — %s
                Required Template Variables to Preserve: %s
                Additional User Instructions: %s

                === ORIGINAL SYSTEM PROMPT ===
                %s

                === ORIGINAL USER TEMPLATE ===
                %s
                """.formatted(
                source.getPrompt().getTitle(),
                source.getPrompt().getCategory().name(),
                objective.name(),
                objective.getGuidance(),
                varSummary,
                extra,
                source.getSystemPrompt() != null ? source.getSystemPrompt() : "(none)",
                source.getUserTemplate()
        );
    }

    private List<String> findMissingVariables(List<String> originalVariables, String optimizedTemplate) {
        List<String> optimizedVars = templateRenderer.extractVariables(optimizedTemplate);
        List<String> missing = new ArrayList<>();
        for (String originalVar : originalVariables) {
            if (!optimizedVars.contains(originalVar)) {
                missing.add(originalVar);
            }
        }
        return missing;
    }

    private String condenseSystemPrompt(String systemPrompt) {
        return systemPrompt
                .replaceAll("(?i)\\bplease\\s+", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private String condenseTemplate(String template) {
        return template
                .replaceAll("(?i)\\bplease\\s+", "")
                .replaceAll("[ \\t]{2,}", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    private String ensureSectionedTemplate(String template, String directive) {
        String trimmed = template.trim();
        if (trimmed.contains(directive)) {
            return trimmed;
        }
        return trimmed + "\n\nRequirements:\n- " + directive;
    }

    private record ParsedOptimization(
            String systemPrompt,
            String userTemplate,
            String rationale,
            String suggestedChangeNote
    ) {
    }
}
