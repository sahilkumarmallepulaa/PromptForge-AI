package com.promptforge.studio.evaluation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.util.LlmJsonSupport;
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
            Provide concise, concrete strengths, weaknesses, and actionable prompt/response improvementSuggestions.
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
        if (judgeExec.getStatus() != ExecutionStatus.SUCCESS) {
            throw new IllegalStateException("AI judge execution did not succeed.");
        }
        String raw = judgeExec.getResponseText();
        if (raw == null || raw.isBlank()) {
            throw new IllegalStateException("AI judge returned an empty response.");
        }
        try {
            String cleaned = LlmJsonSupport.stripJsonFences(raw);
            JsonNode node = objectMapper.readTree(cleaned);
            if (!node.isObject()) {
                throw new IllegalStateException("Judge payload must be a JSON object.");
            }

            int correctness = parseScore(node.get("correctnessScore"), "correctnessScore");
            int completeness = parseScore(node.get("completenessScore"), "completenessScore");
            int adherence = parseScore(node.get("adherenceScore"), "adherenceScore");
            int clarity = parseScore(node.get("clarityScore"), "clarityScore");

            String strengths = LlmJsonSupport.readTextOrArray(node.get("strengths"), "");
            String weaknesses = LlmJsonSupport.readTextOrArray(node.get("weaknesses"), "");
            String suggestions = LlmJsonSupport.readTextOrArray(node.get("improvementSuggestions"), "");

            if (strengths.isBlank() && weaknesses.isBlank() && suggestions.isBlank()) {
                throw new IllegalStateException("AI judge omitted qualitative rubric feedback.");
            }

            return new EvaluationOutcome(
                    EvaluationMode.AI_LLM_JUDGE,
                    correctness,
                    completeness,
                    adherence,
                    clarity,
                    strengths.isBlank() ? "Evaluated by AI judge." : strengths,
                    weaknesses.isBlank() ? "No major weaknesses noted." : weaknesses,
                    suggestions.isBlank() ? "No additional changes suggested." : suggestions,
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
                Target Model: %s

                === SYSTEM PROMPT ===
                %s

                === USER PROMPT ===
                %s

                === GENERATED RESPONSE ===
                %s
                """.formatted(
                target.getModelName() != null ? target.getModelName() : "unknown",
                target.getRenderedSystemPrompt() != null ? target.getRenderedSystemPrompt() : "(none)",
                target.getRenderedUserPrompt(),
                target.getResponseText()
        );
    }

    private int parseScore(JsonNode scoreNode, String fieldName) {
        if (scoreNode == null || scoreNode.isNull()) {
            throw new IllegalArgumentException("Missing judge criterion score: " + fieldName);
        }
        int parsed;
        if (scoreNode.isIntegralNumber() && scoreNode.canConvertToInt()) {
            parsed = scoreNode.asInt();
        } else if (scoreNode.isTextual()) {
            try {
                parsed = Integer.parseInt(scoreNode.asText().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Non-integer judge criterion score for " + fieldName);
            }
        } else {
            throw new IllegalArgumentException("Invalid judge criterion score type for " + fieldName);
        }
        if (parsed < 1 || parsed > 5) {
            throw new IllegalArgumentException("Judge criterion score out of range 1..5 for " + fieldName + ": " + parsed);
        }
        return parsed;
    }
}
