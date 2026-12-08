package com.promptforge.studio.prompt.dto;

import com.promptforge.studio.prompt.entity.PromptCategory;
import java.time.Instant;
import java.util.List;

public record PromptDetailResponse(
        Long id,
        String title,
        String description,
        PromptCategory category,
        String tags,
        Long activeVersionId,
        boolean archived,
        Instant createdAt,
        Instant updatedAt,
        List<PromptVersionResponse> versions
) {
}
