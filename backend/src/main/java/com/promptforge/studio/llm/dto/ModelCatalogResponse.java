package com.promptforge.studio.llm.dto;

import java.math.BigDecimal;
import java.util.List;

public record ModelCatalogResponse(
        String activeProvider,
        String defaultModel,
        boolean apiKeyConfigured,
        List<ModelInfoResponse> models
) {
    public record ModelInfoResponse(
            String name,
            String displayName,
            String providerLabel,
            BigDecimal inputCostPer1m,
            BigDecimal outputCostPer1m
    ) {
    }
}
