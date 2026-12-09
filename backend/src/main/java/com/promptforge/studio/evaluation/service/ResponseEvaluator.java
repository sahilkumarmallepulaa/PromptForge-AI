package com.promptforge.studio.evaluation.service;

import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.execution.entity.LlmExecution;

public interface ResponseEvaluator {

    EvaluationOutcome evaluate(LlmExecution targetExecution, String judgeModelOverride);

    record EvaluationOutcome(
            EvaluationMode evaluationMode,
            int correctnessScore,
            int completenessScore,
            int adherenceScore,
            int clarityScore,
            String strengths,
            String weaknesses,
            String improvementSuggestions,
            String evaluatorModel,
            LlmExecution judgeExecution,
            String rawPayload
    ) {
    }
}
