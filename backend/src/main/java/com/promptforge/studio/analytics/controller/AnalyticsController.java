package com.promptforge.studio.analytics.controller;

import com.promptforge.studio.analytics.dto.AnalyticsOverviewResponse;
import com.promptforge.studio.analytics.service.AnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public AnalyticsOverviewResponse getOverview(@RequestParam(defaultValue = "20") int limit) {
        return analyticsService.getOverview(limit);
    }
}
