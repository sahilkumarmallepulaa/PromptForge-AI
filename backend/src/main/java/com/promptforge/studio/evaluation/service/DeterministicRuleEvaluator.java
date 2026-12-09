package com.promptforge.studio.evaluation.service;

import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.evaluation.service.ResponseEvaluator.EvaluationOutcome;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.LlmExecution;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Transparent deterministic rule-based evaluator used when no live AI judge
 * is configured (e.g., mock provider mode) or as an explicitly labeled fallback.
 */
@Component
public class DeterministicRuleEvaluator {

    public static final String MODEL_ID = "deterministic-rubric-v1";

    public EvaluationOutcome evaluate(LlmExecution targetExecution, String fallbackNotice) {
        String response = targetExecution.getResponseText();
        if (targetExecution.getStatus() != ExecutionStatus.SUCCESS || response == null || response.isBlank()) {
            String note = targetExecution.getErrorMessage() != null
                    ? targetExecution.getErrorMessage()
                    : "Execution failed or returned empty output.";
            return new EvaluationOutcome(
                    EvaluationMode.DETERMINISTIC_RULE_BASED,
                    1,
                    1,
                    1,
                    1,
                    "None — target execution did not produce a valid response.",
                    appendNotice("Target execution failed: " + note, fallbackNotice),
                    "Verify model configuration, API key, and prompt template inputs before re-running.",
                    MODEL_ID,
                    null,
                    "{\"mode\":\"DETERMINISTIC_RULE_BASED\",\"reason\":\"target_execution_failed\"}"
            );
        }

        String lowerResponse = response.toLowerCase(Locale.ROOT);
        String combinedPrompt = (
                (targetExecution.getRenderedSystemPrompt() != null ? targetExecution.getRenderedSystemPrompt() : "")
                        + " "
                        + (targetExecution.getRenderedUserPrompt() != null ? targetExecution.getRenderedUserPrompt() : "")
        ).toLowerCase(Locale.ROOT);

        List<String> strengths = new ArrayList<>();
        List<String> weaknesses = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        // 1. Correctness / technical accuracy (heuristic signals)
        int correctness = 3;
        boolean hasCodeFence = response.contains("```");
        boolean hasBalancedFences = countOccurrences(response, "```") % 2 == 0;
        boolean hasTechnicalTokens = lowerResponse.contains("class ")
                || lowerResponse.contains("function ")
                || lowerResponse.contains("select ")
                || lowerResponse.contains("@test")
                || lowerResponse.contains("@transactional")
                || lowerResponse.contains("index")
                || lowerResponse.contains("exception")
                || response.contains("`");
        if (hasTechnicalTokens && hasBalancedFences) {
            correctness += 1;
            strengths.add("Contains concrete technical symbols with balanced code formatting.");
        }
        if (hasCodeFence && hasBalancedFences && !lowerResponse.contains("todo")) {
            correctness += 1;
        } else if (!hasBalancedFences) {
            correctness -= 1;
            weaknesses.add("Contains unclosed markdown code fences.");
        }
        if (lowerResponse.contains("todo") || lowerResponse.contains("placeholder")) {
            correctness = Math.max(2, correctness - 1);
            weaknesses.add("Output includes TODO or placeholder markers.");
        }

        // 2. Completeness / edge cases
        int completeness = 2;
        if (response.length() >= 120) {
            completeness += 1;
        } else {
            weaknesses.add("Response is short (" + response.length() + " chars) and may lack depth.");
            suggestions.add("Ask the prompt for concrete steps, edge cases, or verification checks.");
        }
        boolean coversEdgeCases = lowerResponse.contains("edge case")
                || lowerResponse.contains("null")
                || lowerResponse.contains("error")
                || lowerResponse.contains("exception")
                || lowerResponse.contains("boundary")
                || lowerResponse.contains("validat");
        if (coversEdgeCases) {
            completeness += 1;
            strengths.add("Explicitly addresses validation, errors, or edge-case handling.");
        } else {
            suggestions.add("Explicitly instruct the model to cover error paths and boundary conditions.");
        }
        double keywordOverlap = computeKeywordOverlap(combinedPrompt, lowerResponse);
        if (keywordOverlap >= 0.25 && response.length() >= 220) {
            completeness += 1;
        }

        // 3. Instruction / format adherence
        int adherence = 3;
        boolean hasStructure = response.contains("\n1.") || response.contains("\n- ") || response.contains("###");
        if (hasStructure) {
            adherence += 1;
            strengths.add("Uses structured lists or headings for readability.");
        } else {
            suggestions.add("Specify an explicit output structure (bullets, numbered steps, or JSON).");
        }
        boolean formatMatched = checkDomainFormatAlignment(combinedPrompt, response, lowerResponse, hasCodeFence);
        if (formatMatched) {
            adherence += 1;
        } else {
            adherence -= 1;
            weaknesses.add("Output does not clearly match domain formatting cues from the prompt.");
        }

        // 4. Clarity / conciseness
        int clarity = 3;
        int effectiveOutputTokens = targetExecution.getEffectiveOutputTokens();
        if (hasStructure && response.length() >= 100 && effectiveOutputTokens <= 800) {
            clarity += 1;
            strengths.add("Concise structure with disciplined output token count (" + effectiveOutputTokens + " tokens).");
        }
        if (response.contains("\n\n") && response.length() <= 3500) {
            clarity += 1;
        } else if (response.length() > 3500) {
            weaknesses.add("Verbose response exceeds 3,500 characters; could be tighter.");
            suggestions.add("Add a brevity or max-bullets constraint in the system prompt.");
        }

        int finalCorrectness = clamp(correctness);
        int finalCompleteness = clamp(completeness);
        int finalAdherence = clamp(adherence);
        int finalClarity = clamp(clarity);

        if (strengths.isEmpty()) {
            strengths.add("Produced a coherent response without execution errors.");
        }
        if (weaknesses.isEmpty()) {
            weaknesses.add("Rule-based check found no major structural issues; verify semantic correctness manually or with a live AI judge.");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("Switch LLM_PROVIDER=openai-compatible to run live AI-as-a-judge evaluation on semantic accuracy.");
        }

        String weaknessText = appendNotice(String.join(" ", weaknesses), fallbackNotice);
        String raw = String.format(
                Locale.ROOT,
                "{\"mode\":\"DETERMINISTIC_RULE_BASED\",\"keywordOverlap\":%.2f,\"outputLength\":%d,\"outputTokens\":%d}",
                keywordOverlap,
                response.length(),
                effectiveOutputTokens
        );

        return new EvaluationOutcome(
                EvaluationMode.DETERMINISTIC_RULE_BASED,
                finalCorrectness,
                finalCompleteness,
                finalAdherence,
                finalClarity,
                String.join(" ", strengths),
                weaknessText,
                String.join(" ", suggestions),
                MODEL_ID,
                null,
                raw
        );
    }

    private boolean checkDomainFormatAlignment(
            String combinedPrompt,
            String response,
            String lowerResponse,
            boolean hasCodeFence
    ) {
        if (combinedPrompt.contains("json")) {
            return response.contains("{") && response.contains("}");
        }
        if (combinedPrompt.contains("junit") || combinedPrompt.contains("unit test")) {
            return lowerResponse.contains("@test") || hasCodeFence;
        }
        if (combinedPrompt.contains("sql") || combinedPrompt.contains("mysql")) {
            return lowerResponse.contains("select")
                    || lowerResponse.contains("index")
                    || lowerResponse.contains("explain");
        }
        if (combinedPrompt.contains("review")) {
            return lowerResponse.contains("correctness")
                    || lowerResponse.contains("bug")
                    || lowerResponse.contains("security")
                    || lowerResponse.contains("maintainability")
                    || response.contains("- ");
        }
        return true;
    }

    private double computeKeywordOverlap(String prompt, String lowerResponse) {
        Set<String> promptWords = Arrays.stream(prompt.split("[^a-z0-9_]+"))
                .filter(w -> w.length() >= 4)
                .collect(Collectors.toSet());
        if (promptWords.isEmpty()) {
            return 0.5;
        }
        long matched = promptWords.stream()
                .filter(lowerResponse::contains)
                .count();
        return (double) matched / promptWords.size();
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(token, idx)) != -1) {
            count++;
            idx += token.length();
        }
        return count;
    }

    private int clamp(int score) {
        return Math.max(1, Math.min(5, score));
    }

    private String appendNotice(String base, String fallbackNotice) {
        if (fallbackNotice == null || fallbackNotice.isBlank()) {
            return base;
        }
        return fallbackNotice + " " + base;
    }
}
