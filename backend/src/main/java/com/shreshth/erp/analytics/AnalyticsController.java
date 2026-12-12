package com.shreshth.erp.analytics;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "MIS Analytics & Reports", description = "Live factory KPIs, yield trends, sales vs collections, and structured operational reports")
public class AnalyticsController {

    private final DashboardService dashboardService;

    public AnalyticsController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/analytics/dashboard")
    @PreAuthorize("isAuthenticated()")
    public AnalyticsDtos.DashboardDto dashboard() {
        return dashboardService.getDashboard();
    }

    @GetMapping("/reports/{type}")
    @PreAuthorize("isAuthenticated()")
    public AnalyticsDtos.ReportTableDto report(@PathVariable String type) {
        return dashboardService.getReport(type);
    }
}
