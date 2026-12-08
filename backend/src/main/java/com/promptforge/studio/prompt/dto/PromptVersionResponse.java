package com.promptforge.studio.prompt.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PromptVersionResponse(
        Long id,
        Long promptId,
        int versionNumber,
        String systemPrompt,
        String userTemplate,
        List<String> detectedVariables,
        String modelName,
        BigDecimal temperature,
        int maxTokens,
        String changeNote,
        int estimatedTemplateTokens,
        boolean active,
        Instant createdAt
) {
}
