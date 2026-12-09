package com.promptforge.studio.comparison.dto;

import com.promptforge.studio.comparison.entity.WinnerSide;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SelectWinnerRequest(
        @NotNull(message = "winnerSide is required")
        WinnerSide winnerSide,

        @Size(max = 500, message = "winnerReason must be at most 500 characters")
        String winnerReason
) {
}
