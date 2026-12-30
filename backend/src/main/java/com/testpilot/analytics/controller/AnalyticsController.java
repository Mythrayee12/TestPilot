package com.testpilot.analytics.controller;

import com.testpilot.analytics.dto.AnalyticsDtos.ProjectAnalyticsResponse;
import com.testpilot.analytics.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/analytics")
@Tag(name = "Analytics", description = "Quality metrics, trends, and CSV/JSON report exports")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get aggregated analytics for a project (empty-DB safe)")
    public ResponseEntity<ProjectAnalyticsResponse> getAnalytics(@PathVariable UUID projectId) {
        return ResponseEntity.ok(analyticsService.getProjectAnalytics(projectId));
    }

    @GetMapping("/export")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Export project quality report as CSV or JSON")
    public ResponseEntity<?> export(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "csv") String format
    ) {
        if ("json".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"testpilot-report.json\"")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(analyticsService.getProjectAnalytics(projectId));
        }
        byte[] csv = analyticsService.exportCsvReport(projectId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"testpilot-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
