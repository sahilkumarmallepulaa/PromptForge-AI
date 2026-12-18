package com.promptforge.studio.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.comparison.entity.ComparisonStatus;
import com.promptforge.studio.evaluation.entity.EvaluationMode;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.TokenSource;
import com.promptforge.studio.prompt.entity.OptimizationObjective;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndIntegrationCoverageTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldAllowFrontendCorsPreflightAndApiRequests() throws Exception {
        mockMvc.perform(options("/api/v1/prompts")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));

        mockMvc.perform(get("/api/v1/models")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }

    @Test
    void shouldFilterPromptsListVersionsAndExposeExecutionsAndEvaluationsEndpoints() throws Exception {
        // Create prompt, archive it, verify search/category/archive filtering
        MvcResult createdRes = mockMvc.perform(post("/api/v1/prompts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Integration Filter Audit",
                                  "description": "Tests search, category, and archive filtering",
                                  "category": "ARCHITECTURE",
                                  "tags": "arch,filter-tag",
                                  "systemPrompt": "You are a principal architect.",
                                  "userTemplate": "Design {{system}} module.",
                                  "modelName": "gpt-4o-mini",
                                  "temperature": 0.25,
                                  "maxTokens": 1500
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createdRes.getResponse().getContentAsString());
        long promptId = createdJson.get("id").asLong();
        long v1Id = createdJson.get("versions").get(0).get("id").asLong();

        mockMvc.perform(get("/api/v1/prompts")
                        .param("search", "filter-tag")
                        .param("category", "ARCHITECTURE")
                        .param("archived", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(promptId));

        mockMvc.perform(get("/api/v1/prompts/{id}/versions", promptId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].versionNumber").value(1));

        // Archive and verify archived=false excludes it while archived=true includes it
        mockMvc.perform(put("/api/v1/prompts/{id}", promptId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Integration Filter Audit",
                                  "description": "Tests search, category, and archive filtering",
                                  "category": "ARCHITECTURE",
                                  "tags": "arch,filter-tag",
                                  "archived": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));

        mockMvc.perform(get("/api/v1/prompts")
                        .param("search", "filter-tag")
                        .param("archived", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/prompts")
                        .param("search", "filter-tag")
                        .param("archived", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Execute and verify ExecutionController + EvaluationController endpoints
        MvcResult runRes = mockMvc.perform(post("/api/v1/prompts/{id}/versions/{versionId}/run", promptId, v1Id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "variables": { "system": "billing" }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long executionId = objectMapper.readTree(runRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/executions")
                        .param("promptId", String.valueOf(promptId))
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(executionId));

        mockMvc.perform(get("/api/v1/executions/{id}", executionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(executionId));

        MvcResult evalRes = mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetExecutionId": %d
                                }
                                """.formatted(executionId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.targetExecutionId").value(executionId))
                .andExpect(jsonPath("$.evaluationMode").value(EvaluationMode.DETERMINISTIC_RULE_BASED.name()))
                .andReturn();
        long evaluationId = objectMapper.readTree(evalRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/evaluations")
                        .param("executionId", String.valueOf(executionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(evaluationId));

        mockMvc.perform(get("/api/v1/evaluations/{id}", evaluationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(evaluationId));

        mockMvc.perform(get("/api/v1/evaluations/999999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/prompts/{id}", promptId))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldOptimizePromptInMockModeSaveImmutableVersionAndCompareWithSharedSettings() throws Exception {
        MvcResult createdRes = mockMvc.perform(post("/api/v1/prompts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Day4 Optimization Target",
                                  "description": "Integration test for optimization and shared A/B settings",
                                  "category": "CODE_REVIEW",
                                  "tags": "day4,optimize",
                                  "systemPrompt": "Please basically make sure to review Java code very carefully.",
                                  "userTemplate": "Please review {{code}} carefully.",
                                  "modelName": "gpt-4o-mini",
                                  "temperature": 0.4,
                                  "maxTokens": 1200
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode promptJson = objectMapper.readTree(createdRes.getResponse().getContentAsString());
        long promptId = promptJson.get("id").asLong();
        long v1Id = promptJson.get("versions").get(0).get("id").asLong();

        // 1. Optimize v1 in mock mode (deterministic, preserves {{code}} and original v1)
        MvcResult optRes = mockMvc.perform(post("/api/v1/prompts/{id}/versions/{versionId}/optimize", promptId, v1Id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "objective": "%s",
                                  "additionalInstructions": "Highlight NPE risks"
                                }
                                """.formatted(OptimizationObjective.TOKEN_EFFICIENCY.name())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promptId").value(promptId))
                .andExpect(jsonPath("$.sourceVersionId").value(v1Id))
                .andExpect(jsonPath("$.optimizationMode").value("MOCK_RULE_BASED"))
                .andExpect(jsonPath("$.provider").value("mock"))
                .andExpect(jsonPath("$.tokenSource").value(TokenSource.ESTIMATED.name()))
                .andExpect(jsonPath("$.detectedVariables[0]").value("code"))
                .andReturn();

        JsonNode optJson = objectMapper.readTree(optRes.getResponse().getContentAsString());

        // 2. Save optimized draft as immutable v2 while preserving v1
        String saveVersionBody = objectMapper.writeValueAsString(java.util.Map.of(
                "systemPrompt", optJson.get("optimizedSystemPrompt").asText(),
                "userTemplate", optJson.get("optimizedUserTemplate").asText(),
                "modelName", "gpt-4o-mini",
                "temperature", 0.2,
                "maxTokens", 1200,
                "changeNote", optJson.get("suggestedChangeNote").asText(),
                "activate", true
        ));

        MvcResult v2Res = mockMvc.perform(post("/api/v1/prompts/{id}/versions", promptId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveVersionBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionNumber").value(2))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();

        long v2Id = objectMapper.readTree(v2Res.getResponse().getContentAsString()).get("id").asLong();

        // Confirm v1 remained immutable
        mockMvc.perform(get("/api/v1/prompts/{id}/versions", promptId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].id").value(v1Id))
                .andExpect(jsonPath("$[1].userTemplate").value("Please review {{code}} carefully."));

        // 3. Compare v1 vs v2 using shared model/temperature/maxTokens overrides
        mockMvc.perform(post("/api/v1/comparisons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Shared Model Override Check",
                                  "versionAId": %d,
                                  "versionBId": %d,
                                  "variables": { "code": "public void save(User u) {}" },
                                  "sharedModelOverride": "gpt-4o",
                                  "temperatureOverride": 0.15,
                                  "maxTokensOverride": 900,
                                  "autoEvaluate": true
                                }
                                """.formatted(v1Id, v2Id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(ComparisonStatus.COMPLETED.name()))
                .andExpect(jsonPath("$.executionA.status").value(ExecutionStatus.SUCCESS.name()))
                .andExpect(jsonPath("$.executionA.modelName").value("gpt-4o"))
                .andExpect(jsonPath("$.executionB.status").value(ExecutionStatus.SUCCESS.name()))
                .andExpect(jsonPath("$.executionB.modelName").value("gpt-4o"));
    }
}
