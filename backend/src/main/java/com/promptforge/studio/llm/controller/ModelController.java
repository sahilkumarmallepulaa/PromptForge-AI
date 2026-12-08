package com.promptforge.studio.llm.controller;

import com.promptforge.studio.llm.dto.ModelCatalogResponse;
import com.promptforge.studio.llm.pricing.PricingCalculator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/models")
public class ModelController {

    private final PricingCalculator pricingCalculator;

    public ModelController(PricingCalculator pricingCalculator) {
        this.pricingCalculator = pricingCalculator;
    }

    @GetMapping
    public ModelCatalogResponse getModels() {
        return pricingCalculator.getCatalog();
    }
}
