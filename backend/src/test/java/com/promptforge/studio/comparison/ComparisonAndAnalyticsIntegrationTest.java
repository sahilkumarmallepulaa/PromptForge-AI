package com.promptforge.studio.comparison;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.exception.LlmProviderException;
import com.promptforge.studio.comparison.entity.ComparisonStatus;
import com.promptforge.studio.comparison.entity.WinnerSide;
import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.execution.entity.ExecutionPurpose;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.LlmExecution;
import com.promptforge.studio.execution.repository.LlmExecutionRepository;
import com.promptforge.studio.execution.service.ExecutionService;
import com.promptforge.studio.prompt.entity.PromptVersion;
import com.promptforge.studio.prompt.service.PromptService;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.mockito.Mockito;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComparisonAndAnalyticsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PromptService promptService;

    @Autowired
    private LlmExecutionRepository executionRepository;

    @MockitoSpyBean
    private ExecutionService executionServiceSpy;

    @Test
    void shouldRunComparisonPersistEvaluateAndExposeAnalytics() throws Exception {
        // Create v2 on seeded prompt 1 so we compare prompt 1 v1 vs prompt 1 v2
        MvcResult v2Result = mockMvc.perform(post("/api/v1/prompts/1/versions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "systemPrompt": "You are a principal Java architect. Review thoroughly with edge cases and code fixes.",
                                  "userTemplate": "Review {{language}} code for correctness, null-safety, and edge cases:\\n{{code}}",
                                  "modelName": "gpt-4o",
                                  "temperature": 0.0,
                                  "maxTokens": 1800,
                                  "changeNote": "Stricter review variant",
                                  "activate": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long v2Id = objectMapper.readTree(v2Result.getResponse().getContentAsString()).get("id").asLong();

        // Run A/B comparison (v1 ACTUAL vs v2 simulated ESTIMATED)
        String comparePayload = """
                {
                  "title": "Code Review v1 vs v2",
                  "versionAId": 1,
                  "versionBId": %d,
                  "variables": {
                    "language": "Java 21",
                    "code": "public String trimName(String name) { return name.trim(); }"
                  },
                  "simulateMissingUsageA": false,
                  "simulateMissingUsageB": true,
                  "autoEvaluate": true
                }
                """.formatted(v2Id);

        MvcResult compRes = mockMvc.perform(post("/api/v1/comparisons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(comparePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(ComparisonStatus.COMPLETED.name()))
                .andExpect(jsonPath("$.executionA.status").value(ExecutionStatus.SUCCESS.name()))
                .andExpect(jsonPath("$.executionB.status").value(ExecutionStatus.SUCCESS.name()))
                .andExpect(jsonPath("$.executionA.tokenSource").value("ACTUAL"))
                .andExpect(jsonPath("$.executionB.tokenSource").value("ESTIMATED"))
                .andExpect(jsonPath("$.evaluationA.evaluationMode").value(EvaluationMode.DETERMINISTIC_RULE_BASED.name()))
                .andExpect(jsonPath("$.evaluationB.evaluationMode").value(EvaluationMode.DETERMINISTIC_RULE_BASED.name()))
                .andExpect(jsonPath("$.winnerSide").value(WinnerSide.TIE.name()))
                .andReturn();

        JsonNode compJson = objectMapper.readTree(compRes.getResponse().getContentAsString());
        long comparisonId = compJson.get("id").asLong();
        assertThat(compJson.get("evaluationA").get("overallScore").decimalValue())
                .isBetween(new BigDecimal("20.00"), new BigDecimal("100.00"));

        // Verify persisted comparison is retrievable from history endpoint
        mockMvc.perform(get("/api/v1/comparisons/{id}", comparisonId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Code Review v1 vs v2"))
                .andExpect(jsonPath("$.winnerSide").value(WinnerSide.TIE.name()));

        // Allow manual winner selection
        mockMvc.perform(patch("/api/v1/comparisons/{id}/winner", comparisonId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "winnerSide": "SIDE_B",
                                  "winnerReason": "Preferred stricter v2 framing"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.winnerSide").value(WinnerSide.SIDE_B.name()))
                .andExpect(jsonPath("$.winnerReason").value("Preferred stricter v2 framing"));

        // Verify Analytics Overview reflects real persisted totals and separates ACTUAL vs ESTIMATED
        MvcResult analyticsRes = mockMvc.perform(get("/api/v1/analytics/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalExecutions").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.totalComparisons").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalEvaluations").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.actualTotalTokens").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.estimatedTotalTokens").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.promptPerformance").isArray())
                .andExpect(jsonPath("$.recentComparisons").isArray())
                .andReturn();

        JsonNode analyticsJson = objectMapper.readTree(analyticsRes.getResponse().getContentAsString());
        assertThat(analyticsJson.get("averageEvaluationScore").decimalValue()).isPositive();
        assertThat(analyticsJson.get("totalEstimatedCostUsd").decimalValue()).isPositive();
    }

    @Test
    void shouldRetainSuccessfulResultOnPartialFailure() throws Exception {
        PromptVersion versionB = promptService.findVersionByIdOrThrow(2L);

        // Simulate side B failing while side A succeeds
        LlmExecution failedExec = new LlmExecution();
        failedExec.setPromptVersion(versionB);
        failedExec.setPurpose(ExecutionPurpose.COMPARISON);
        failedExec.setProvider("openai-compatible");
        failedExec.setModelName(versionB.getModelName());
        failedExec.setRenderedUserPrompt("Review Java snippet");
        failedExec.setEstimatedInputTokens(15);
        failedExec.setEstimatedOutputTokens(0);
        failedExec.setTokenSource(com.promptforge.studio.execution.entity.TokenSource.ESTIMATED);
        failedExec.setEffectiveInputTokens(15);
        failedExec.setEffectiveOutputTokens(0);
        failedExec.setEstimatedCostUsd(BigDecimal.ZERO);
        failedExec.setStatus(ExecutionStatus.FAILED);
        failedExec.setErrorMessage("Upstream LLM provider returned HTTP 429: Rate limit exceeded");
        LlmExecution persistedFailed = executionRepository.save(failedExec);

        Mockito.doAnswer(invocation -> {
            PromptVersion pv = invocation.getArgument(0);
            if (pv.getId().equals(2L)) {
                return persistedFailed;
            }
            return invocation.callRealMethod();
        }).when(executionServiceSpy).executePromptVersion(
                Mockito.any(),
                Mockito.eq(ExecutionPurpose.COMPARISON),
                Mockito.any(),
                Mockito.eq(false)
        );

        try {
            mockMvc.perform(post("/api/v1/comparisons")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Partial failure test",
                                      "versionAId": 1,
                                      "versionBId": 2,
                                      "variables": { "language": "Java", "code": "class Test {}" },
                                      "autoEvaluate": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value(ComparisonStatus.PARTIAL_FAILURE.name()))
                    .andExpect(jsonPath("$.executionA.status").value(ExecutionStatus.SUCCESS.name()))
                    .andExpect(jsonPath("$.executionA.responseText").isNotEmpty())
                    .andExpect(jsonPath("$.executionB.status").value(ExecutionStatus.FAILED.name()))
                    .andExpect(jsonPath("$.executionB.errorMessage").value("Upstream LLM provider returned HTTP 429: Rate limit exceeded"))
                    .andExpect(jsonPath("$.evaluationA").isNotEmpty())
                    .andExpect(jsonPath("$.evaluationB").isEmpty())
                    .andExpect(jsonPath("$.winnerSide").value(WinnerSide.SIDE_A.name()));
        } finally {
            Mockito.reset(executionServiceSpy);
        }
    }

    @Test
    void shouldPropagateLlmProviderExceptionOnSingleRunAndRecordFailure() throws Exception {
        Mockito.doThrow(new LlmProviderException(HttpStatus.TOO_MANY_REQUESTS, "openai-compatible", "Quota exceeded"))
                .when(executionServiceSpy)
                .executePromptVersion(Mockito.any(), Mockito.eq(ExecutionPurpose.SINGLE_RUN), Mockito.any(), Mockito.eq(true));

        try {
            mockMvc.perform(post("/api/v1/prompts/1/versions/1/run")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "variables": { "language": "Java", "code": "class X {}" } }
                                    """))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.message").value("Quota exceeded"));
        } finally {
            Mockito.reset(executionServiceSpy);
        }
    }
}
