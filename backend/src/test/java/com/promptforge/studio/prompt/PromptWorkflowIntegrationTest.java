package com.promptforge.studio.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.execution.entity.TokenSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PromptWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldLoadSeededPromptsAndValidateBadRequests() throws Exception {
        mockMvc.perform(get("/api/v1/prompts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$[0].title").isNotEmpty());

        mockMvc.perform(post("/api/v1/prompts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "",
                                  "category": "CODE_REVIEW",
                                  "userTemplate": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.userTemplate").exists());
    }

    @Test
    void shouldSupportFullPromptCrudImmutableVersioningAndTokenClassification() throws Exception {
        // 1. Create prompt + initial v1
        String createPayload = """
                {
                  "title": "API Error Handling Reviewer",
                  "description": "Checks REST controllers for proper error responses",
                  "category": "CODE_REVIEW",
                  "tags": "spring,rest,validation",
                  "systemPrompt": "You are a Spring Boot API reviewer.",
                  "userTemplate": "Review this {{language}} controller:\\n{{code}}",
                  "modelName": "gpt-4o-mini",
                  "temperature": 0.2,
                  "maxTokens": 1200,
                  "changeNote": "Initial draft"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/prompts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("API Error Handling Reviewer"))
                .andExpect(jsonPath("$.versions.length()").value(1))
                .andExpect(jsonPath("$.versions[0].versionNumber").value(1))
                .andExpect(jsonPath("$.versions[0].active").value(true))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long promptId = createdJson.get("id").asLong();
        long v1Id = createdJson.get("versions").get(0).get("id").asLong();

        // 2. Update metadata (does not mutate v1)
        String updatePayload = """
                {
                  "title": "Spring REST Controller Reviewer",
                  "description": "Checks validation and HTTP status codes",
                  "category": "CODE_REVIEW",
                  "tags": "spring,rest",
                  "archived": false
                }
                """;

        mockMvc.perform(put("/api/v1/prompts/{id}", promptId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Spring REST Controller Reviewer"));

        // 3. Create immutable v2
        String v2Payload = """
                {
                  "systemPrompt": "You are a strict Java 21 and Spring Boot 3 API reviewer.",
                  "userTemplate": "Review {{language}} controller and check DTO validation:\\n{{code}}",
                  "modelName": "gpt-4o",
                  "temperature": 0.15,
                  "maxTokens": 1600,
                  "changeNote": "Added DTO validation focus",
                  "activate": true
                }
                """;

        MvcResult v2Result = mockMvc.perform(post("/api/v1/prompts/{id}/versions", promptId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(v2Payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionNumber").value(2))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.modelName").value("gpt-4o"))
                .andReturn();

        long v2Id = objectMapper.readTree(v2Result.getResponse().getContentAsString()).get("id").asLong();

        // Verify v1 remained immutable
        mockMvc.perform(get("/api/v1/prompts/{id}", promptId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeVersionId").value(v2Id))
                .andExpect(jsonPath("$.versions.length()").value(2))
                .andExpect(jsonPath("$.versions[1].versionNumber").value(1))
                .andExpect(jsonPath("$.versions[1].modelName").value("gpt-4o-mini"));

        // 4. Switch active version back to v1
        mockMvc.perform(post("/api/v1/prompts/{id}/versions/{versionId}/activate", promptId, v1Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeVersionId").value(v1Id));

        // 5. Run v1 with MockLlmClient returning usage -> ACTUAL token classification
        MvcResult actualRun = mockMvc.perform(post("/api/v1/prompts/{id}/versions/{versionId}/run", promptId, v1Id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "variables": {
                                    "language": "Java",
                                    "code": "@RestController class DemoController {}"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("mock"))
                .andExpect(jsonPath("$.tokenSource").value(TokenSource.ACTUAL.name()))
                .andExpect(jsonPath("$.actualInputTokens").isNumber())
                .andExpect(jsonPath("$.actualOutputTokens").isNumber())
                .andExpect(jsonPath("$.estimatedInputTokens").isNumber())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andReturn();

        JsonNode actualRunJson = objectMapper.readTree(actualRun.getResponse().getContentAsString());
        assertThat(actualRunJson.get("effectiveInputTokens").asInt())
                .isEqualTo(actualRunJson.get("actualInputTokens").asInt());

        // 6. Run v2 simulating missing provider usage -> ESTIMATED token classification
        MvcResult estimatedRun = mockMvc.perform(post("/api/v1/prompts/{id}/versions/{versionId}/run", promptId, v2Id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "variables": {
                                    "language": "Java 21",
                                    "code": "public record CreateOrderRequest(String sku) {}"
                                  },
                                  "simulateMissingUsage": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenSource").value(TokenSource.ESTIMATED.name()))
                .andExpect(jsonPath("$.actualInputTokens").isEmpty())
                .andExpect(jsonPath("$.actualOutputTokens").isEmpty())
                .andExpect(jsonPath("$.estimatedInputTokens").isNumber())
                .andExpect(jsonPath("$.estimatedOutputTokens").isNumber())
                .andReturn();

        JsonNode estimatedRunJson = objectMapper.readTree(estimatedRun.getResponse().getContentAsString());
        assertThat(estimatedRunJson.get("effectiveInputTokens").asInt())
                .isEqualTo(estimatedRunJson.get("estimatedInputTokens").asInt());
        assertThat(estimatedRunJson.get("effectiveOutputTokens").asInt())
                .isEqualTo(estimatedRunJson.get("estimatedOutputTokens").asInt());

        // 7. Execution history lists both runs
        mockMvc.perform(get("/api/v1/prompts/{id}/executions", promptId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // 8. Delete prompt cleanly
        mockMvc.perform(delete("/api/v1/prompts/{id}", promptId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/prompts/{id}", promptId))
                .andExpect(status().isNotFound());
    }
}
