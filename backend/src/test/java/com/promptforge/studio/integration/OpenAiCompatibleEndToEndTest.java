package com.promptforge.studio.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.comparison.entity.ComparisonStatus;
import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.TokenSource;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenAiCompatibleEndToEndTest {

    private static HttpServer server;
    private static final AtomicReference<Function<String, StubReply>> HANDLER = new AtomicReference<>();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeAll
    static void startStubServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", OpenAiCompatibleEndToEndTest::handleExchange);
        server.start();
    }

    @AfterAll
    static void stopStubServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @DynamicPropertySource
    static void configureOpenAiProvider(DynamicPropertyRegistry registry) {
        int port = server.getAddress().getPort();
        registry.add("app.llm.provider", () -> "openai-compatible");
        registry.add("app.llm.base-url", () -> "http://127.0.0.1:" + port + "/v1");
        registry.add("app.llm.api-key", () -> "test-openai-key");
    }

    @Test
    void shouldExecuteWithOpenAiProviderUsageAndRunAiJudgeEvaluation() throws Exception {
        HANDLER.set(requestBody -> {
            if (requestBody.contains("strict software engineering output evaluator")) {
                return new StubReply(200, """
                        {
                          "model": "gpt-4o-mini",
                          "choices": [
                            {
                              "message": {
                                "role": "assistant",
                                "content": "{\\"correctnessScore\\":5,\\"completenessScore\\":4,\\"adherenceScore\\":5,\\"clarityScore\\":4,\\"strengths\\":\\"Clear null check\\",\\"weaknesses\\":\\"None\\",\\"improvementSuggestions\\":\\"Add Javadoc\\"}"
                              }
                            }
                          ],
                          "usage": {
                            "prompt_tokens": 110,
                            "completion_tokens": 45
                          }
                        }
                        """);
            }
            return new StubReply(200, """
                    {
                      "model": "gpt-4o-mini",
                      "choices": [
                        {
                          "message": {
                            "role": "assistant",
                            "content": "### Review\\n- Validate input with `Objects.requireNonNull`."
                          }
                        }
                      ],
                      "usage": {
                        "prompt_tokens": 40,
                        "completion_tokens": 20
                      }
                    }
                    """);
        });

        MvcResult runRes = mockMvc.perform(post("/api/v1/prompts/1/versions/1/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "variables": { "language": "Java 21", "code": "void f(String x) {}" }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("openai-compatible"))
                .andExpect(jsonPath("$.tokenSource").value(TokenSource.ACTUAL.name()))
                .andExpect(jsonPath("$.actualInputTokens").value(40))
                .andExpect(jsonPath("$.actualOutputTokens").value(20))
                .andExpect(jsonPath("$.estimatedCostUsd").value(0.000018))
                .andReturn();

        long executionId = objectMapper.readTree(runRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult evalRes = mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetExecutionId": %d
                                }
                                """.formatted(executionId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.evaluationMode").value(EvaluationMode.AI_LLM_JUDGE.name()))
                .andExpect(jsonPath("$.overallScore").value(91.00))
                .andExpect(jsonPath("$.judgeTokens").value(155))
                .andExpect(jsonPath("$.judgeTokenSource").value(TokenSource.ACTUAL.name()))
                .andReturn();

        JsonNode evalJson = objectMapper.readTree(evalRes.getResponse().getContentAsString());
        assertThat(evalJson.get("judgeExecutionId").asLong()).isPositive();
    }

    @Test
    void shouldClassifyAsEstimatedWhenOpenAiCompatibleProviderOmitsUsage() throws Exception {
        HANDLER.set(requestBody -> new StubReply(200, """
                {
                  "model": "gpt-4o-mini",
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "Response without provider usage block."
                      }
                    }
                  ]
                }
                """));

        MvcResult runRes = mockMvc.perform(post("/api/v1/prompts/1/versions/1/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "variables": { "language": "Java 21", "code": "record Item(int id) {}" }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("openai-compatible"))
                .andExpect(jsonPath("$.tokenSource").value(TokenSource.ESTIMATED.name()))
                .andExpect(jsonPath("$.actualInputTokens").isEmpty())
                .andExpect(jsonPath("$.actualOutputTokens").isEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(runRes.getResponse().getContentAsString());
        assertThat(json.get("effectiveInputTokens").asInt()).isEqualTo(json.get("estimatedInputTokens").asInt());
        assertThat(json.get("effectiveOutputTokens").asInt()).isEqualTo(json.get("estimatedOutputTokens").asInt());
        assertThat(json.get("estimatedCostUsd").decimalValue()).isPositive();
    }

    @Test
    void shouldFallbackToDeterministicEvaluatorWithoutRollbackWhenAiJudgeFailsDuringComparison() throws Exception {
        HANDLER.set(requestBody -> {
            if (requestBody.contains("strict software engineering output evaluator")) {
                return new StubReply(500, """
                        { "error": { "message": "Judge upstream outage" } }
                        """);
            }
            return new StubReply(200, """
                    {
                      "model": "gpt-4o-mini",
                      "choices": [
                        {
                          "message": {
                            "role": "assistant",
                            "content": "### Review\\n- Validate inputs and handle null edge cases."
                          }
                        }
                      ],
                      "usage": {
                        "prompt_tokens": 35,
                        "completion_tokens": 18
                      }
                    }
                    """);
        });

        mockMvc.perform(post("/api/v1/comparisons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Judge Fallback Verification",
                                  "versionAId": 1,
                                  "versionBId": 2,
                                  "variables": { "language": "Java", "code": "class Order {}" },
                                  "autoEvaluate": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(ComparisonStatus.COMPLETED.name()))
                .andExpect(jsonPath("$.executionA.status").value(ExecutionStatus.SUCCESS.name()))
                .andExpect(jsonPath("$.executionB.status").value(ExecutionStatus.SUCCESS.name()))
                .andExpect(jsonPath("$.evaluationA.evaluationMode").value(EvaluationMode.DETERMINISTIC_RULE_BASED.name()))
                .andExpect(jsonPath("$.evaluationB.evaluationMode").value(EvaluationMode.DETERMINISTIC_RULE_BASED.name()));
    }

    @Test
    void shouldOptimizePromptWithLiveAiProviderAndHandleInvalidOptimizerOutput() throws Exception {
        HANDLER.set(requestBody -> {
            if (requestBody.contains("senior prompt engineering specialist")) {
                return new StubReply(200, """
                        {
                          "model": "gpt-4o-mini",
                          "choices": [
                            {
                              "message": {
                                "role": "assistant",
                                "content": "```json\\n{\\"optimizedSystemPrompt\\":\\"Review {{language}} code cleanly and concisely.\\",\\"optimizedUserTemplate\\":\\"Audit this {{language}} code for bugs and security issues:\\\\n{{code}}\\",\\"rationale\\":\\"Tightened wording and preserved placeholders.\\",\\"suggestedChangeNote\\":\\"AI-optimized for clarity\\"}\\n```"
                              }
                            }
                          ],
                          "usage": {
                            "prompt_tokens": 64,
                            "completion_tokens": 42
                          }
                        }
                        """);
            }
            return new StubReply(500, "{\"error\":{\"message\":\"Unexpected call\"}}");
        });

        mockMvc.perform(post("/api/v1/prompts/1/versions/1/optimize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "objective": "CLARITY",
                                  "additionalInstructions": "Keep review checklist short"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.optimizationMode").value("AI_LLM_OPTIMIZER"))
                .andExpect(jsonPath("$.provider").value("openai-compatible"))
                .andExpect(jsonPath("$.tokenSource").value(TokenSource.ACTUAL.name()))
                .andExpect(jsonPath("$.effectiveInputTokens").value(64))
                .andExpect(jsonPath("$.effectiveOutputTokens").value(42))
                .andExpect(jsonPath("$.optimizedUserTemplate").value("Audit this {{language}} code for bugs and security issues:\n{{code}}"))
                .andExpect(jsonPath("$.detectedVariables[0]").value("language"))
                .andExpect(jsonPath("$.detectedVariables[1]").value("code"));

        // Invalid non-JSON response from AI optimizer should fail cleanly with 502 Bad Gateway
        HANDLER.set(requestBody -> new StubReply(200, """
                {
                  "model": "gpt-4o-mini",
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "Here is an unformatted text rewrite without JSON."
                      }
                    }
                  ]
                }
                """));

        mockMvc.perform(post("/api/v1/prompts/1/versions/1/optimize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "objective": "CLARITY"
                                }
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("invalid JSON")));
    }

    private static void handleExchange(HttpExchange exchange) throws IOException {
        String auth = exchange.getRequestHeaders().getFirst("Authorization");
        String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (!"Bearer test-openai-key".equals(auth)) {
            byte[] err = "{\"error\":{\"message\":\"Unauthorized\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(401, err.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(err);
            }
            return;
        }
        StubReply reply = HANDLER.get().apply(requestBody);
        byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(reply.status(), bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private record StubReply(int status, String body) {
    }
}
