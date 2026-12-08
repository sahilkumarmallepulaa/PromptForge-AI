package com.promptforge.studio.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.exception.LlmProviderException;
import com.promptforge.studio.llm.client.OpenAiCompatibleLlmClient;
import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.dto.LlmRequest;
import com.promptforge.studio.llm.dto.LlmResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OpenAiCompatibleLlmClientTest {

    private MockRestServiceServer mockServer;
    private LlmProperties properties;
    private OpenAiCompatibleLlmClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();

        properties = new LlmProperties();
        properties.setBaseUrl("https://api.example.test/v1");
        properties.setApiKey("test-secret-key");
        properties.setDefaultModel("gpt-4o-mini");

        client = new OpenAiCompatibleLlmClient(builder.build(), properties, new ObjectMapper());
    }

    @Test
    void shouldCaptureActualTokenUsageWhenProviderReturnsUsage() {
        String body = """
                {
                  "model": "gpt-4o-mini",
                  "choices": [
                    { "message": { "role": "assistant", "content": "Use Constructor Injection." } }
                  ],
                  "usage": {
                    "prompt_tokens": 42,
                    "completion_tokens": 11
                  }
                }
                """;

        mockServer.expect(requestTo("https://api.example.test/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-secret-key"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        LlmResponse response = client.generate(
                new LlmRequest("gpt-4o-mini", "You are concise.", "Give a Spring tip.", 0.2, 300)
        );

        assertThat(response.hasActualUsage()).isTrue();
        assertThat(response.actualInputTokens()).isEqualTo(42);
        assertThat(response.actualOutputTokens()).isEqualTo(11);
        assertThat(response.content()).isEqualTo("Use Constructor Injection.");
        mockServer.verify();
    }

    @Test
    void shouldReturnNullActualTokensWhenProviderOmitsUsage() {
        String body = """
                {
                  "model": "custom-model",
                  "choices": [
                    { "message": { "role": "assistant", "content": "Response without usage metadata" } }
                  ]
                }
                """;

        mockServer.expect(requestTo("https://api.example.test/v1/chat/completions"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        LlmResponse response = client.generate(
                new LlmRequest("custom-model", null, "Hello", 0.3, 200)
        );

        assertThat(response.hasActualUsage()).isFalse();
        assertThat(response.actualInputTokens()).isNull();
        assertThat(response.actualOutputTokens()).isNull();
        assertThat(response.content()).isEqualTo("Response without usage metadata");
        mockServer.verify();
    }

    @Test
    void shouldThrowClearExceptionWhenRateLimitedAndNeverExposeApiKey() {
        String errBody = """
                { "error": { "message": "Rate limit exceeded" } }
                """;

        mockServer.expect(requestTo("https://api.example.test/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errBody));

        assertThatThrownBy(() -> client.generate(
                new LlmRequest("gpt-4o-mini", null, "Test", 0.2, 100)
        ))
                .isInstanceOf(LlmProviderException.class)
                .hasMessageContaining("429")
                .hasMessageContaining("Rate limit exceeded")
                .hasMessageNotContaining("test-secret-key");
    }

    @Test
    void shouldRejectMissingApiKeyForRemoteEndpoints() {
        properties.setApiKey("");

        assertThatThrownBy(() -> client.generate(
                new LlmRequest("gpt-4o-mini", null, "Test", 0.2, 100)
        ))
                .isInstanceOf(LlmProviderException.class)
                .hasMessageContaining("LLM API key is missing");
    }
}
