package com.testpilot.analytics.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record CycleTrendPoint(
            UUID cycleId,
            String cycleName,
            LocalDate startDate,
            long total,
            long passed,
            long failed,
            long blocked,
            long skipped,
            double passRatePercent,
            double failureRatePercent
    ) {
    }

    public record ModuleDefectCount(String moduleName, long count) {
    }

    public record ProjectAnalyticsResponse(
            UUID projectId,
            long totalTestCases,
            long activeTestCases,
            long archivedTestCases,
            long totalExecutions,
            Map<String, Long> executionsByStatus,
            double passPercentage,
            double failurePercentage,
            long totalDefects,
            Map<String, Long> defectsBySeverity,
            Map<String, Long> defectsByStatus,
            long resolvedDefects,
            Double avgResolutionHours,
            List<ModuleDefectCount> defectsByModule,
            List<CycleTrendPoint> historicalTrends
    ) {
    }
}
