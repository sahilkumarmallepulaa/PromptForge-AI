package com.promptforge.studio.llm.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.exception.LlmProviderException;
import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.dto.LlmRequest;
import com.promptforge.studio.llm.dto.LlmResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class OpenAiCompatibleLlmClient implements LlmClient {

    public static final String PROVIDER_ID = "openai-compatible";

    private final RestClient restClient;
    private final LlmProperties properties;
    private final ObjectMapper objectMapper;

    public OpenAiCompatibleLlmClient(
            @Qualifier("openAiRestClient") RestClient openAiRestClient,
            LlmProperties properties,
            ObjectMapper objectMapper
    ) {
        this.restClient = openAiRestClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public LlmResponse generate(LlmRequest request) {
        String endpoint = resolveCompletionsEndpoint(properties.getBaseUrl());
        boolean localEndpoint = endpoint.contains("localhost") || endpoint.contains("127.0.0.1");
        String apiKey = properties.getApiKey() != null ? properties.getApiKey().trim() : "";

        if (!localEndpoint && apiKey.isEmpty()) {
            throw new LlmProviderException(
                    HttpStatus.BAD_REQUEST,
                    PROVIDER_ID,
                    "LLM API key is missing. Set LLM_API_KEY in .env or switch LLM_PROVIDER=mock."
            );
        }

        String model = request.modelName() != null && !request.modelName().isBlank()
                ? request.modelName()
                : properties.getDefaultModel();

        Map<String, Object> payload = buildPayload(request, model);
        long startNanos = System.nanoTime();

        try {
            RestClient.RequestBodySpec spec = restClient.post()
                    .uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON);

            if (!apiKey.isEmpty()) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
            }

            String rawBody = spec.body(payload).retrieve().body(String.class);
            int latencyMs = Math.max(1, (int) ((System.nanoTime() - startNanos) / 1_000_000));
            return parseResponse(rawBody, model, latencyMs);
        } catch (RestClientResponseException ex) {
            String detail = extractProviderErrorMessage(ex.getResponseBodyAsString());
            throw new LlmProviderException(
                    ex.getStatusCode(),
                    PROVIDER_ID,
                    "Upstream LLM provider returned HTTP " + ex.getStatusCode().value() + ": " + detail
            );
        } catch (ResourceAccessException ex) {
            throw new LlmProviderException(
                    HttpStatus.BAD_GATEWAY,
                    PROVIDER_ID,
                    "Unable to reach LLM provider endpoint: " + ex.getMessage()
            );
        }
    }

    private Map<String, Object> buildPayload(LlmRequest request, String model) {
        List<Map<String, String>> messages = new ArrayList<>();
        if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
            messages.add(Map.of("role", "system", "content", request.systemPrompt()));
        }
        messages.add(Map.of("role", "user", "content", request.userPrompt()));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", messages);
        payload.put("temperature", request.temperature());
        if (request.maxTokens() > 0) {
            payload.put("max_tokens", request.maxTokens());
        }
        return payload;
    }

    private LlmResponse parseResponse(String rawBody, String fallbackModel, int latencyMs) {
        if (rawBody == null || rawBody.isBlank()) {
            throw new LlmProviderException(HttpStatus.BAD_GATEWAY, PROVIDER_ID, "Empty response from LLM provider");
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new LlmProviderException(
                        HttpStatus.BAD_GATEWAY,
                        PROVIDER_ID,
                        "LLM response did not contain any choices"
                );
            }

            String content = choices.get(0).path("message").path("content").asText("");
            String resolvedModel = root.path("model").asText(fallbackModel);

            JsonNode usage = root.path("usage");
            Integer actualInputTokens = usage.hasNonNull("prompt_tokens")
                    ? usage.get("prompt_tokens").asInt()
                    : null;
            Integer actualOutputTokens = usage.hasNonNull("completion_tokens")
                    ? usage.get("completion_tokens").asInt()
                    : null;

            return new LlmResponse(
                    PROVIDER_ID,
                    resolvedModel,
                    content,
                    actualInputTokens,
                    actualOutputTokens,
                    latencyMs
            );
        } catch (LlmProviderException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new LlmProviderException(
                    HttpStatus.BAD_GATEWAY,
                    PROVIDER_ID,
                    "Failed to parse LLM JSON response"
            );
        }
    }

    private String extractProviderErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "No error details returned";
        }
        try {
            JsonNode node = objectMapper.readTree(responseBody);
            String msg = node.path("error").path("message").asText();
            if (msg != null && !msg.isBlank()) {
                return msg;
            }
        } catch (Exception ignored) {
            // Fall through to safe truncation below
        }
        return responseBody.length() > 200 ? responseBody.substring(0, 200) + "..." : responseBody;
    }

    static String resolveCompletionsEndpoint(String baseUrl) {
        String normalized = (baseUrl == null || baseUrl.isBlank())
                ? "https://api.openai.com/v1"
                : baseUrl.trim().replaceAll("/+$", "");
        if (normalized.endsWith("/chat/completions")) {
            return normalized;
        }
        return normalized + "/chat/completions";
    }
}
