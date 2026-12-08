package com.promptforge.studio.llm;

import static org.assertj.core.api.Assertions.assertThat;

import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.config.LlmProperties.ModelProperties;
import com.promptforge.studio.llm.pricing.PricingCalculator;
import com.promptforge.studio.llm.token.TokenEstimator;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class TokenAndPricingTest {

    private final TokenEstimator estimator = new TokenEstimator();

    @Test
    void shouldEstimateZeroForBlankAndPositiveForCodeOrProse() {
        assertThat(estimator.estimateTokens(null)).isZero();
        assertThat(estimator.estimateTokens("   ")).isZero();
        assertThat(estimator.estimateTokens("public record Order(Long id, String status) {}")).isGreaterThan(5);
        assertThat(estimator.estimateChatPromptTokens("You are a reviewer.", "Check this method"))
                .isGreaterThan(estimator.estimateTokens("Check this method"));
    }

    @Test
    void shouldCalculateEstimatedUsdCostWithSixDecimalPlaces() {
        LlmProperties props = new LlmProperties();
        ModelProperties gptMini = new ModelProperties();
        gptMini.setName("gpt-4o-mini");
        gptMini.setInputCostPer1m(new BigDecimal("0.15"));
        gptMini.setOutputCostPer1m(new BigDecimal("0.60"));
        props.setModels(List.of(gptMini));

        PricingCalculator calculator = new PricingCalculator(props);
        // 1,000,000 input ($0.15) + 500,000 output ($0.30) = $0.450000
        BigDecimal cost = calculator.calculateEstimatedCostUsd("gpt-4o-mini", 1_000_000, 500_000);
        assertThat(cost).isEqualByComparingTo("0.450000");

        // Fallback rate should still return a valid non-negative BigDecimal
        BigDecimal customCost = calculator.calculateEstimatedCostUsd("custom-unknown-model", 1000, 1000);
        assertThat(customCost).isEqualByComparingTo("0.000750");
    }
}
