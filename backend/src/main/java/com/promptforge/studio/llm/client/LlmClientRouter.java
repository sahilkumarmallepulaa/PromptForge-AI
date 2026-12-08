package com.promptforge.studio.llm.client;

import com.promptforge.studio.common.exception.BadRequestException;
import com.promptforge.studio.llm.config.LlmProperties;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class LlmClientRouter {

    private final Map<String, LlmClient> clientsByProvider;
    private final LlmProperties properties;

    public LlmClientRouter(List<LlmClient> clients, LlmProperties properties) {
        this.clientsByProvider = clients.stream()
                .collect(Collectors.toMap(LlmClient::providerId, Function.identity()));
        this.properties = properties;
    }

    public LlmClient activeClient() {
        String configured = properties.getProvider() != null
                ? properties.getProvider().trim().toLowerCase()
                : MockLlmClient.PROVIDER_ID;

        LlmClient client = clientsByProvider.get(configured);
        if (client == null) {
            throw new BadRequestException(
                    "Unsupported LLM provider '" + configured + "'. Allowed values: mock, openai-compatible"
            );
        }
        return client;
    }
}
