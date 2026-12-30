package com.testpilot.insights.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class InsightsDtos {

    private InsightsDtos() {
    }

    public record InsightRecommendation(
            String category,
            String severity,
            String title,
            String explanation,
            String recommendation,
            Map<String, Object> evidence
    ) {
    }

    public record FlakyTestSummary(
            UUID testCaseId,
            String caseKey,
            String title,
            int totalRuns,
            int failCount,
            int statusFlips,
            double flakinessScore
    ) {
    }

    public record ProjectInsightsResponse(
            UUID projectId,
            List<FlakyTestSummary> repeatedlyFailingAndFlakyTests,
            List<InsightRecommendation> recommendations
    ) {
    }
}
