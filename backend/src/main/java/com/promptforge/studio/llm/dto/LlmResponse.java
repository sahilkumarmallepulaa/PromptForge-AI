package com.promptforge.studio.llm.dto;

public record LlmResponse(
        String provider,
        String modelName,
        String content,
        Integer actualInputTokens,
        Integer actualOutputTokens,
        int latencyMs
) {
    public boolean hasActualUsage() {
        return actualInputTokens != null && actualOutputTokens != null;
    }
}
