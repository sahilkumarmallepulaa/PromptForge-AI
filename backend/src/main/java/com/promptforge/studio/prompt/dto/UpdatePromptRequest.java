package com.promptforge.studio.prompt.dto;

import com.promptforge.studio.prompt.entity.PromptCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdatePromptRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @Size(max = 2000, message = "Description must be at most 2000 characters")
        String description,

        @NotNull(message = "Category is required")
        PromptCategory category,

        @Size(max = 255, message = "Tags must be at most 255 characters")
        String tags,

        Boolean archived
) {
}
