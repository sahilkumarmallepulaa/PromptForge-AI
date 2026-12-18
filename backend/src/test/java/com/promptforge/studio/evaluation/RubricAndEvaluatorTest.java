package com.promptforge.studio.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.exception.BadRequestException;
import com.promptforge.studio.comparison.entity.WinnerSide;
import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.evaluation.entity.PromptEvaluation;
import com.promptforge.studio.evaluation.service.DeterministicRuleEvaluator;
import com.promptforge.studio.evaluation.service.ResponseEvaluator.EvaluationOutcome;
import com.promptforge.studio.evaluation.service.RoutingResponseEvaluator;
import com.promptforge.studio.evaluation.service.RubricScoringCalculator;
import com.promptforge.studio.evaluation.service.RubricScoringCalculator.WinnerDecision;
import com.promptforge.studio.execution.entity.ExecutionPurpose;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.LlmExecution;
import com.promptforge.studio.execution.entity.TokenSource;
import com.promptforge.studio.execution.service.ExecutionService;
import com.promptforge.studio.llm.client.LlmClient;
import com.promptforge.studio.llm.client.LlmClientRouter;
import com.promptforge.studio.llm.client.MockLlmClient;
import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.token.TokenEstimator;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RubricAndEvaluatorTest {

    private final RubricScoringCalculator calculator = new RubricScoringCalculator();

    @Test
    void shouldCalculateExactWeightedScoreOutOf100AndValidateBounds() {
        // (0.35*4 + 0.25*3 + 0.20*5 + 0.20*4) * 20 = (1.40 + 0.75 + 1.00 + 0.80) * 20 = 79.00
        BigDecimal score = calculator.calculateWeightedScore(4, 3, 5, 4);
        assertThat(score).isEqualByComparingTo("79.00");

        assertThat(calculator.calculateWeightedScore(5, 5, 5, 5)).isEqualByComparingTo("100.00");
        assertThat(calculator.calculateWeightedScore(1, 1, 1, 1)).isEqualByComparingTo("20.00");

        assertThatThrownBy(() -> calculator.calculateWeightedScore(0, 3, 3, 3))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> calculator.calculateWeightedScore(4, 6, 3, 3))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldIdentifyWinnerAndHandleTiesExplicitly() {
        PromptEvaluation evalA = new PromptEvaluation();
        evalA.setOverallScore(new BigDecimal("85.00"));
        PromptEvaluation evalB = new PromptEvaluation();
        evalB.setOverallScore(new BigDecimal("85.00"));

        WinnerDecision tieDecision = calculator.determineWinner(
                evalA, evalB, ExecutionStatus.SUCCESS, ExecutionStatus.SUCCESS
        );
        assertThat(tieDecision.winnerSide()).isEqualTo(WinnerSide.TIE);
        assertThat(tieDecision.reason()).contains("85.00");

        evalA.setOverallScore(new BigDecimal("92.00"));
        WinnerDecision sideADecision = calculator.determineWinner(
                evalA, evalB, ExecutionStatus.SUCCESS, ExecutionStatus.SUCCESS
        );
        assertThat(sideADecision.winnerSide()).isEqualTo(WinnerSide.SIDE_A);

        WinnerDecision partialDecision = calculator.determineWinner(
                null, evalB, ExecutionStatus.FAILED, ExecutionStatus.SUCCESS
        );
        assertThat(partialDecision.winnerSide()).isEqualTo(WinnerSide.SIDE_B);
    }

    @Test
    void shouldUseDeterministicRuleModeWhenProviderIsMockAndAiJudgeWhenRealProviderActive() {
        LlmProperties props = new LlmProperties();
        MockLlmClient mockClient = new MockLlmClient(props, new TokenEstimator());
        LlmClientRouter router = mock(LlmClientRouter.class);
        ExecutionService executionService = mock(ExecutionService.class);
        DeterministicRuleEvaluator ruleEvaluator = new DeterministicRuleEvaluator();

        RoutingResponseEvaluator routingEvaluator = new RoutingResponseEvaluator(
                router,
                executionService,
                ruleEvaluator,
                props,
                new ObjectMapper()
        );

        LlmExecution target = new LlmExecution();
        target.setStatus(ExecutionStatus.SUCCESS);
        target.setRenderedUserPrompt("Review Java class for null edge cases");
        target.setResponseText("### Review\n- Handle null input.\n```java\nif (x == null) throw new IllegalArgumentException();\n```");
        target.setEffectiveOutputTokens(45);

        // 1. Mock mode -> MUST use deterministic rule-based evaluator (never fake AI judge)
        when(router.activeClient()).thenReturn(mockClient);
        EvaluationOutcome ruleOutcome = routingEvaluator.evaluate(target, null);
        assertThat(ruleOutcome.evaluationMode()).isEqualTo(EvaluationMode.DETERMINISTIC_RULE_BASED);
        assertThat(ruleOutcome.evaluatorModel()).isEqualTo(DeterministicRuleEvaluator.MODEL_ID);
        assertThat(ruleOutcome.judgeExecution()).isNull();

        // 2. Real provider active -> uses AI judge and links judge execution
        LlmClient realClient = mock(LlmClient.class);
        when(realClient.providerId()).thenReturn("openai-compatible");
        when(router.activeClient()).thenReturn(realClient);

        LlmExecution judgeExec = new LlmExecution();
        judgeExec.setPurpose(ExecutionPurpose.EVALUATION);
        judgeExec.setStatus(ExecutionStatus.SUCCESS);
        judgeExec.setModelName("gpt-4o-mini");
        judgeExec.setTokenSource(TokenSource.ACTUAL);
        judgeExec.setResponseText("""
                ```json
                {
                  "correctnessScore": 5,
                  "completenessScore": 4,
                  "adherenceScore": 5,
                  "clarityScore": 4,
                  "strengths": "Solid null guard and concise Java snippet.",
                  "weaknesses": "Could note unit test verification.",
                  "improvementSuggestions": "Add a brief unit test example."
                }
                ```
                """);
        when(executionService.executeRawPrompt(any(), any(), any(), any(), any(), any(Double.class), any(Integer.class), any(Boolean.class), any(Boolean.class)))
                .thenReturn(judgeExec);

        EvaluationOutcome aiOutcome = routingEvaluator.evaluate(target, null);
        assertThat(aiOutcome.evaluationMode()).isEqualTo(EvaluationMode.AI_LLM_JUDGE);
        assertThat(aiOutcome.correctnessScore()).isEqualTo(5);
        assertThat(aiOutcome.completenessScore()).isEqualTo(4);
        assertThat(aiOutcome.adherenceScore()).isEqualTo(5);
        assertThat(aiOutcome.clarityScore()).isEqualTo(4);
        assertThat(aiOutcome.judgeExecution()).isSameAs(judgeExec);
    }

    @Test
    void shouldAcceptArrayFeedbackAndFallbackCleanlyOnInvalidAiJudgeScores() {
        LlmProperties props = new LlmProperties();
        LlmClientRouter router = mock(LlmClientRouter.class);
        ExecutionService executionService = mock(ExecutionService.class);
        LlmClient realClient = mock(LlmClient.class);
        when(realClient.providerId()).thenReturn("openai-compatible");
        when(router.activeClient()).thenReturn(realClient);

        RoutingResponseEvaluator routingEvaluator = new RoutingResponseEvaluator(
                router,
                executionService,
                new DeterministicRuleEvaluator(),
                props,
                new ObjectMapper()
        );

        LlmExecution target = new LlmExecution();
        target.setStatus(ExecutionStatus.SUCCESS);
        target.setModelName("gpt-4o-mini");
        target.setRenderedUserPrompt("Review Java service method.");
        target.setResponseText("### Findings\n- Null check missing.\n- Add explicit validation.");
        target.setEffectiveOutputTokens(40);

        LlmExecution arrayFeedbackExec = new LlmExecution();
        arrayFeedbackExec.setStatus(ExecutionStatus.SUCCESS);
        arrayFeedbackExec.setModelName("gpt-4o-mini");
        arrayFeedbackExec.setResponseText("""
                {
                  "correctnessScore": 4,
                  "completenessScore": 4,
                  "adherenceScore": 5,
                  "clarityScore": 4,
                  "strengths": ["Clear headings", "Direct advice"],
                  "weaknesses": "Brief example",
                  "improvementSuggestions": ["Show unit test"]
                }
                """);
        when(executionService.executeRawPrompt(any(), any(), any(), any(), any(), any(Double.class), any(Integer.class), any(Boolean.class), any(Boolean.class)))
                .thenReturn(arrayFeedbackExec);

        EvaluationOutcome arrayOutcome = routingEvaluator.evaluate(target, null);
        assertThat(arrayOutcome.evaluationMode()).isEqualTo(EvaluationMode.AI_LLM_JUDGE);
        assertThat(arrayOutcome.strengths()).isEqualTo("Clear headings; Direct advice");
        assertThat(arrayOutcome.improvementSuggestions()).isEqualTo("Show unit test");

        // Out-of-range score triggers deterministic fallback instead of corrupting evaluation
        LlmExecution outOfRangeExec = new LlmExecution();
        outOfRangeExec.setStatus(ExecutionStatus.SUCCESS);
        outOfRangeExec.setResponseText("""
                {
                  "correctnessScore": 6,
                  "completenessScore": 4,
                  "adherenceScore": 5,
                  "clarityScore": 4,
                  "strengths": "Solid",
                  "weaknesses": "None",
                  "improvementSuggestions": "None"
                }
                """);
        when(executionService.executeRawPrompt(any(), any(), any(), any(), any(), any(Double.class), any(Integer.class), any(Boolean.class), any(Boolean.class)))
                .thenReturn(outOfRangeExec);

        EvaluationOutcome fallbackOutcome = routingEvaluator.evaluate(target, null);
        assertThat(fallbackOutcome.evaluationMode()).isEqualTo(EvaluationMode.DETERMINISTIC_RULE_BASED);
        assertThat(fallbackOutcome.judgeExecution()).isNull();
        assertThat(fallbackOutcome.weaknesses()).contains("live AI judge call failed");
    }
}
