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
import com.promptforge.studio.evaluation.entity.EvaluationMode;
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
}
