package com.ttncrm.reporting.web;

import com.ttncrm.reporting.application.AdvancedAnalyticsService;
import com.ttncrm.reporting.application.AdvancedAnalyticsService.AdvancedAnalyticsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class AnalyticsController {

    private final AdvancedAnalyticsService analyticsService;

    public AnalyticsController(AdvancedAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics")
    public AdvancedAnalyticsResponse analytics(@RequestParam(defaultValue = "6") int months) {
        return analyticsService.getAnalytics(months);
    }
}
