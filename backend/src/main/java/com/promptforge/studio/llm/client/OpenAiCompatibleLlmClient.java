package com.promptforge.studio.llm.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.studio.common.exception.LlmProviderException;
import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.dto.LlmRequest;
import com.promptforge.studio.llm.dto.LlmResponse;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
        boolean localEndpoint = isLocalEndpoint(endpoint);
        String apiKey = properties.getApiKey() != null ? properties.getApiKey().trim() : "";

        if (!localEndpoint && apiKey.isEmpty()) {
            throw new LlmProviderException(
                    HttpStatus.BAD_REQUEST,
                    PROVIDER_ID,
                    "LLM API key is missing. Set LLM_API_KEY environment variable or switch LLM_PROVIDER=mock."
            );
        }

        String model = request.modelName() != null && !request.modelName().isBlank()
                ? request.modelName().trim()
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
            String detail = redactApiKey(extractProviderErrorMessage(ex.getResponseBodyAsString()), apiKey);
            int statusValue = ex.getStatusCode().value();
            String message;
            if (statusValue == HttpStatus.UNAUTHORIZED.value() || statusValue == HttpStatus.FORBIDDEN.value()) {
                message = "Authentication failed with LLM provider (HTTP " + statusValue + "). Verify LLM_API_KEY: " + detail;
            } else if (statusValue == HttpStatus.TOO_MANY_REQUESTS.value()) {
                message = "Rate limit exceeded by LLM provider (HTTP 429): " + detail;
            } else {
                message = "Upstream LLM provider returned HTTP " + statusValue + ": " + detail;
            }
            throw new LlmProviderException(ex.getStatusCode(), PROVIDER_ID, message);
        } catch (ResourceAccessException ex) {
            if (isTimeoutException(ex)) {
                throw new LlmProviderException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        PROVIDER_ID,
                        "LLM provider request timed out: " + redactApiKey(ex.getMessage(), apiKey)
                );
            }
            throw new LlmProviderException(
                    HttpStatus.BAD_GATEWAY,
                    PROVIDER_ID,
                    "Unable to reach LLM provider endpoint: " + redactApiKey(ex.getMessage(), apiKey)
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
            if (!root.isObject()) {
                throw new LlmProviderException(
                        HttpStatus.BAD_GATEWAY,
                        PROVIDER_ID,
                        "LLM response JSON root must be an object"
                );
            }
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new LlmProviderException(
                        HttpStatus.BAD_GATEWAY,
                        PROVIDER_ID,
                        "LLM response did not contain any choices"
                );
            }

            String content = extractMessageContent(choices.get(0).path("message").path("content"));
            if (content.isBlank()) {
                throw new LlmProviderException(
                        HttpStatus.BAD_GATEWAY,
                        PROVIDER_ID,
                        "LLM response contained empty assistant content"
                );
            }

            String modelNodeText = root.path("model").isTextual() ? root.path("model").asText() : "";
            String resolvedModel = !modelNodeText.isBlank() ? modelNodeText : fallbackModel;

            JsonNode usage = root.path("usage");
            Integer actualInputTokens = parseNonNegativeInt(usage.get("prompt_tokens"));
            Integer actualOutputTokens = parseNonNegativeInt(usage.get("completion_tokens"));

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

    private String extractMessageContent(JsonNode contentNode) {
        if (contentNode == null || contentNode.isMissingNode() || contentNode.isNull()) {
            return "";
        }
        if (contentNode.isTextual()) {
            return contentNode.asText("");
        }
        if (contentNode.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : contentNode) {
                String text = part.isTextual()
                        ? part.asText("")
                        : part.path("text").asText("");
                if (!text.isEmpty()) {
                    sb.append(text);
                }
            }
            return sb.toString();
        }
        return "";
    }

    private Integer parseNonNegativeInt(JsonNode node) {
        if (node == null || node.isNull() || !node.isIntegralNumber() || !node.canConvertToInt()) {
            return null;
        }
        int val = node.asInt();
        return val >= 0 ? val : null;
    }

    private String extractProviderErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "No error details returned";
        }
        try {
            JsonNode node = objectMapper.readTree(responseBody);
            JsonNode errNode = node.path("error");
            String msg = errNode.isTextual()
                    ? errNode.asText()
                    : errNode.path("message").asText();
            if (msg == null || msg.isBlank()) {
                msg = node.path("message").asText();
            }
            if (msg != null && !msg.isBlank()) {
                return msg;
            }
        } catch (Exception ignored) {
            // Fall through to safe truncation below
        }
        return responseBody.length() > 200 ? responseBody.substring(0, 200) + "..." : responseBody;
    }

    private boolean isTimeoutException(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException) {
                return true;
            }
            String msg = current.getMessage();
            if (msg != null && msg.toLowerCase(Locale.ROOT).contains("timed out")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String redactApiKey(String text, String apiKey) {
        if (text == null) {
            return "Unknown provider error";
        }
        if (apiKey != null && !apiKey.isBlank()) {
            return text.replace(apiKey, "[REDACTED]");
        }
        return text;
    }

    private boolean isLocalEndpoint(String endpoint) {
        try {
            String host = URI.create(endpoint).getHost();
            return "localhost".equalsIgnoreCase(host)
                    || "127.0.0.1".equals(host)
                    || "::1".equals(host)
                    || "[::1]".equals(host);
        } catch (Exception ex) {
            return false;
        }
    }

    static String resolveCompletionsEndpoint(String baseUrl) {
        String normalized = (baseUrl == null || baseUrl.isBlank())
                ? "https://api.openai.com/v1"
                : baseUrl.trim().replaceAll("/+$", "");
        String endpoint = normalized.endsWith("/chat/completions")
                ? normalized
                : normalized + "/chat/completions";
        try {
            URI uri = URI.create(endpoint);
            String scheme = uri.getScheme();
            if (scheme == null
                    || (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))
                    || uri.getHost() == null
                    || uri.getHost().isBlank()) {
                throw new LlmProviderException(
                        HttpStatus.BAD_REQUEST,
                        PROVIDER_ID,
                        "Invalid LLM_BASE_URL configuration: expected an http(s) URL with a valid host."
                );
            }
            return endpoint;
        } catch (LlmProviderException ex) {
            throw ex;
        } catch (IllegalArgumentException ex) {
            throw new LlmProviderException(
                    HttpStatus.BAD_REQUEST,
                    PROVIDER_ID,
                    "Invalid LLM_BASE_URL configuration: " + ex.getMessage()
            );
        }
    }
}
