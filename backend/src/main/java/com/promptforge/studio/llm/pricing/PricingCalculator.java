package com.promptforge.studio.llm.pricing;

import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.config.LlmProperties.ModelProperties;
import com.promptforge.studio.llm.dto.ModelCatalogResponse;
import com.promptforge.studio.llm.dto.ModelCatalogResponse.ModelInfoResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class PricingCalculator {

    private static final BigDecimal ONE_MILLION = new BigDecimal("1000000");
    private static final BigDecimal FALLBACK_INPUT_RATE = new BigDecimal("0.15");
    private static final BigDecimal FALLBACK_OUTPUT_RATE = new BigDecimal("0.60");

    private final LlmProperties properties;

    public PricingCalculator(LlmProperties properties) {
        this.properties = properties;
    }

    public BigDecimal calculateEstimatedCostUsd(String modelName, int inputTokens, int outputTokens) {
        ModelRates rates = resolveRates(modelName);
        BigDecimal inputCost = BigDecimal.valueOf(Math.max(0, inputTokens))
                .divide(ONE_MILLION, 10, RoundingMode.HALF_UP)
                .multiply(rates.inputCostPer1m());
        BigDecimal outputCost = BigDecimal.valueOf(Math.max(0, outputTokens))
                .divide(ONE_MILLION, 10, RoundingMode.HALF_UP)
                .multiply(rates.outputCostPer1m());
        return inputCost.add(outputCost).setScale(6, RoundingMode.HALF_UP);
    }

    public ModelCatalogResponse getCatalog() {
        List<ModelInfoResponse> models = properties.getModels().stream()
                .map(model -> new ModelInfoResponse(
                        model.getName(),
                        model.getDisplayName() != null ? model.getDisplayName() : model.getName(),
                        model.getProviderLabel() != null ? model.getProviderLabel() : "Configured",
                        model.getInputCostPer1m(),
                        model.getOutputCostPer1m()
                ))
                .toList();

        boolean apiKeyConfigured = properties.getApiKey() != null && !properties.getApiKey().isBlank();
        return new ModelCatalogResponse(
                properties.getProvider(),
                properties.getDefaultModel(),
                apiKeyConfigured,
                models
        );
    }

    private ModelRates resolveRates(String modelName) {
        if (modelName != null) {
            for (ModelProperties model : properties.getModels()) {
                if (modelName.equalsIgnoreCase(model.getName())) {
                    return new ModelRates(model.getInputCostPer1m(), model.getOutputCostPer1m());
                }
            }
        }
        return new ModelRates(FALLBACK_INPUT_RATE, FALLBACK_OUTPUT_RATE);
    }

    private record ModelRates(BigDecimal inputCostPer1m, BigDecimal outputCostPer1m) {
    }
}
