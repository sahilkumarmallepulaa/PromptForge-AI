package com.promptforge.studio.prompt.dto;

import com.promptforge.studio.prompt.entity.PromptCategory;
import java.time.Instant;

public record PromptSummaryResponse(
        Long id,
        String title,
        String description,
        PromptCategory category,
        String tags,
        Long activeVersionId,
        Integer activeVersionNumber,
        String activeModelName,
        long versionCount,
        boolean archived,
        Instant createdAt,
        Instant updatedAt
) {
}
