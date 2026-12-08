package com.promptforge.studio.llm.client;

import com.promptforge.studio.llm.dto.LlmRequest;
import com.promptforge.studio.llm.dto.LlmResponse;

public interface LlmClient {

    String providerId();

    LlmResponse generate(LlmRequest request);
}
