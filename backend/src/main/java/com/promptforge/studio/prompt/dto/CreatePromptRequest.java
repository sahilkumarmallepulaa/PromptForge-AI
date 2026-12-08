package com.promptforge.studio.prompt.dto;

import com.promptforge.studio.prompt.entity.PromptCategory;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreatePromptRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @Size(max = 2000, message = "Description must be at most 2000 characters")
        String description,

        @NotNull(message = "Category is required")
        PromptCategory category,

        @Size(max = 255, message = "Tags must be at most 255 characters")
        String tags,

        String systemPrompt,

        @NotBlank(message = "User prompt template is required")
        String userTemplate,

        @Size(max = 80, message = "Model name must be at most 80 characters")
        String modelName,

        @DecimalMin(value = "0.0", message = "Temperature must be >= 0.0")
        @DecimalMax(value = "2.0", message = "Temperature must be <= 2.0")
        BigDecimal temperature,

        @Min(value = 64, message = "Max tokens must be >= 64")
        @Max(value = 32000, message = "Max tokens must be <= 32000")
        Integer maxTokens,

        @Size(max = 255, message = "Change note must be at most 255 characters")
        String changeNote
) {
}
