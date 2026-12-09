package com.promptforge.studio.evaluation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.execution.entity.ExecutionPurpose;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.LlmExecution;
import com.promptforge.studio.execution.service.ExecutionService;
import com.promptforge.studio.llm.client.LlmClient;
import com.promptforge.studio.llm.client.LlmClientRouter;
import com.promptforge.studio.llm.client.MockLlmClient;
import com.promptforge.studio.llm.config.LlmProperties;
import org.springframework.stereotype.Component;

/**
 * Uses the configured live LLM provider as a structured judge when available.
 * When running in mock mode (or if a live judge fails), explicitly routes to
 * {@link DeterministicRuleEvaluator} so mock outputs are never misrepresented as AI evaluations.
 */
@Component
public class RoutingResponseEvaluator implements ResponseEvaluator {

    private static final String JUDGE_SYSTEM_PROMPT = """
            You are a strict software engineering output evaluator.
            Score the assistant response from 1 to 5 (integers only) on these 4 criteria:
            - correctnessScore (35% weight): technical accuracy, valid syntax, no hallucinated APIs
            - completenessScore (25% weight): covers requirements, edge cases, error paths
            - adherenceScore (20% weight): follows instructions, target stack, and output format
            - clarityScore (20% weight): readable, structured, concise

            Anchor guide: 1 = broken/off-topic, 3 = acceptable with gaps, 5 = production-grade.
            Return ONLY valid JSON with exact keys:
            {"correctnessScore":int,"completenessScore":int,"adherenceScore":int,"clarityScore":int,"strengths":string,"weaknesses":string,"improvementSuggestions":string}
            """;

    private final LlmClientRouter llmClientRouter;
    private final ExecutionService executionService;
    private final DeterministicRuleEvaluator deterministicRuleEvaluator;
    private final LlmProperties llmProperties;
    private final ObjectMapper objectMapper;

    public RoutingResponseEvaluator(
            LlmClientRouter llmClientRouter,
            ExecutionService executionService,
            DeterministicRuleEvaluator deterministicRuleEvaluator,
            LlmProperties llmProperties,
            ObjectMapper objectMapper
    ) {
        this.llmClientRouter = llmClientRouter;
        this.executionService = executionService;
        this.deterministicRuleEvaluator = deterministicRuleEvaluator;
        this.llmProperties = llmProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public EvaluationOutcome evaluate(LlmExecution targetExecution, String judgeModelOverride) {
        if (targetExecution.getStatus() != ExecutionStatus.SUCCESS
                || targetExecution.getResponseText() == null
                || targetExecution.getResponseText().isBlank()) {
            return deterministicRuleEvaluator.evaluate(targetExecution, null);
        }

        LlmClient activeClient = llmClientRouter.activeClient();
        if (MockLlmClient.PROVIDER_ID.equals(activeClient.providerId())) {
            return deterministicRuleEvaluator.evaluate(targetExecution, null);
        }

        String judgeModel = (judgeModelOverride != null && !judgeModelOverride.isBlank())
                ? judgeModelOverride.trim()
                : llmProperties.getDefaultModel();

        String userPrompt = buildJudgeUserPrompt(targetExecution);
        try {
            LlmExecution judgeExec = executionService.executeRawPrompt(
                    null,
                    ExecutionPurpose.EVALUATION,
                    judgeModel,
                    JUDGE_SYSTEM_PROMPT,
                    userPrompt,
                    0.1,
                    700,
                    false,
                    true
            );
            return parseAiJudgeResponse(judgeExec);
        } catch (RuntimeException ex) {
            return deterministicRuleEvaluator.evaluate(
                    targetExecution,
                    "[Deterministic rule-based fallback used because live AI judge call failed: " + ex.getMessage() + "]"
            );
        }
    }

    private EvaluationOutcome parseAiJudgeResponse(LlmExecution judgeExec) {
        String raw = judgeExec.getResponseText();
        try {
            String cleaned = stripJsonFences(raw);
            JsonNode node = objectMapper.readTree(cleaned);

            int correctness = clampScore(node.path("correctnessScore").asInt(0));
            int completeness = clampScore(node.path("completenessScore").asInt(0));
            int adherence = clampScore(node.path("adherenceScore").asInt(0));
            int clarity = clampScore(node.path("clarityScore").asInt(0));

            String strengths = node.path("strengths").asText("Evaluated by AI judge.");
            String weaknesses = node.path("weaknesses").asText("None noted.");
            String suggestions = node.path("improvementSuggestions").asText("None noted.");

            return new EvaluationOutcome(
                    EvaluationMode.AI_LLM_JUDGE,
                    correctness,
                    completeness,
                    adherence,
                    clarity,
                    strengths,
                    weaknesses,
                    suggestions,
                    judgeExec.getModelName(),
                    judgeExec,
                    raw
            );
        } catch (Exception ex) {
            throw new IllegalStateException("AI judge returned invalid rubric JSON: " + ex.getMessage(), ex);
        }
    }

    private String buildJudgeUserPrompt(LlmExecution target) {
        return """
                === SYSTEM PROMPT ===
                %s

                === USER PROMPT ===
                %s

                === GENERATED RESPONSE ===
                %s
                """.formatted(
                target.getRenderedSystemPrompt() != null ? target.getRenderedSystemPrompt() : "(none)",
                target.getRenderedUserPrompt(),
                target.getResponseText()
        );
    }

    static String stripJsonFences(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline != -1) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1).trim();
        }
        return trimmed.trim();
    }

    private int clampScore(int rawScore) {
        if (rawScore < 1 || rawScore > 5) {
            throw new IllegalArgumentException("Judge criterion score out of range 1..5: " + rawScore);
        }
        return rawScore;
    }
}
