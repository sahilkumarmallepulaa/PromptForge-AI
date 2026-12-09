package com.promptforge.studio.evaluation.service;

import com.promptforge.studio.common.exception.BadRequestException;
import com.promptforge.studio.comparison.entity.WinnerSide;
import com.promptforge.studio.evaluation.entity.PromptEvaluation;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class RubricScoringCalculator {

    public static final BigDecimal WEIGHT_CORRECTNESS = new BigDecimal("0.35");
    public static final BigDecimal WEIGHT_COMPLETENESS = new BigDecimal("0.25");
    public static final BigDecimal WEIGHT_ADHERENCE = new BigDecimal("0.20");
    public static final BigDecimal WEIGHT_CLARITY = new BigDecimal("0.20");
    private static final BigDecimal SCALE_TO_100 = new BigDecimal("20");

    public BigDecimal calculateWeightedScore(
            int correctness,
            int completeness,
            int adherence,
            int clarity
    ) {
        validateRange("correctness", correctness);
        validateRange("completeness", completeness);
        validateRange("adherence", adherence);
        validateRange("clarity", clarity);

        BigDecimal weightedAvg = BigDecimal.valueOf(correctness).multiply(WEIGHT_CORRECTNESS)
                .add(BigDecimal.valueOf(completeness).multiply(WEIGHT_COMPLETENESS))
                .add(BigDecimal.valueOf(adherence).multiply(WEIGHT_ADHERENCE))
                .add(BigDecimal.valueOf(clarity).multiply(WEIGHT_CLARITY));

        return weightedAvg.multiply(SCALE_TO_100).setScale(2, RoundingMode.HALF_UP);
    }

    public WinnerDecision determineWinner(
            PromptEvaluation evalA,
            PromptEvaluation evalB,
            ExecutionStatus statusA,
            ExecutionStatus statusB
    ) {
        boolean aSuccess = statusA == ExecutionStatus.SUCCESS;
        boolean bSuccess = statusB == ExecutionStatus.SUCCESS;

        if (aSuccess && !bSuccess) {
            return new WinnerDecision(WinnerSide.SIDE_A, "Prompt A succeeded while Prompt B failed to execute.");
        }
        if (bSuccess && !aSuccess) {
            return new WinnerDecision(WinnerSide.SIDE_B, "Prompt B succeeded while Prompt A failed to execute.");
        }
        if (!aSuccess && !bSuccess) {
            return new WinnerDecision(null, "Both executions failed; no winner determined.");
        }

        if (evalA == null || evalB == null) {
            return new WinnerDecision(null, "Evaluations have not been completed for both outputs yet.");
        }

        int cmp = evalA.getOverallScore().compareTo(evalB.getOverallScore());
        if (cmp > 0) {
            return new WinnerDecision(
                    WinnerSide.SIDE_A,
                    "Prompt A scored " + evalA.getOverallScore() + "/100 vs Prompt B " + evalB.getOverallScore() + "/100."
            );
        }
        if (cmp < 0) {
            return new WinnerDecision(
                    WinnerSide.SIDE_B,
                    "Prompt B scored " + evalB.getOverallScore() + "/100 vs Prompt A " + evalA.getOverallScore() + "/100."
            );
        }
        return new WinnerDecision(
                WinnerSide.TIE,
                "Tie: both outputs achieved an identical weighted score of " + evalA.getOverallScore() + "/100."
        );
    }

    private void validateRange(String name, int score) {
        if (score < 1 || score > 5) {
            throw new BadRequestException("Criterion score '" + name + "' must be between 1 and 5, got: " + score);
        }
    }

    public record WinnerDecision(WinnerSide winnerSide, String reason) {
    }
}
