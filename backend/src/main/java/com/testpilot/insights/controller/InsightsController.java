package com.testpilot.insights.controller;

import com.testpilot.insights.dto.InsightsDtos.ProjectInsightsResponse;
import com.testpilot.insights.service.QualityInsightsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/insights")
@Tag(name = "Quality Insights", description = "Explainable rule-based quality recommendations")
public class InsightsController {

    private final QualityInsightsService insightsService;

    public InsightsController(QualityInsightsService insightsService) {
        this.insightsService = insightsService;
    }

    @GetMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Generate explainable quality insights for a project")
    public ResponseEntity<ProjectInsightsResponse> getInsights(@PathVariable UUID projectId) {
        return ResponseEntity.ok(insightsService.generateInsights(projectId));
    }
}
