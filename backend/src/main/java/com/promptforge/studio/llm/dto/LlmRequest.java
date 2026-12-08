package com.promptforge.studio.llm.dto;

public record LlmRequest(
        String modelName,
        String systemPrompt,
        String userPrompt,
        double temperature,
        int maxTokens,
        boolean simulateMissingUsage
) {
    public LlmRequest(String modelName, String systemPrompt, String userPrompt, double temperature, int maxTokens) {
        this(modelName, systemPrompt, userPrompt, temperature, maxTokens, false);
    }
}
