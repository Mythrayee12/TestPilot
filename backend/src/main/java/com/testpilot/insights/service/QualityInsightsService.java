package com.testpilot.insights.service;

import com.testpilot.analytics.dto.AnalyticsDtos.CycleTrendPoint;
import com.testpilot.analytics.dto.AnalyticsDtos.ModuleDefectCount;
import com.testpilot.analytics.dto.AnalyticsDtos.ProjectAnalyticsResponse;
import com.testpilot.analytics.service.AnalyticsService;
import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.repository.TestExecutionRepository;
import com.testpilot.insights.dto.InsightsDtos.FlakyTestSummary;
import com.testpilot.insights.dto.InsightsDtos.InsightRecommendation;
import com.testpilot.insights.dto.InsightsDtos.ProjectInsightsResponse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic, explainable rule-based quality insights engine.
 * Surfaces repeatedly failing tests, flaky tests (PASS/FAIL oscillation),
 * defect-heavy modules, and rising failure-rate trends.
 */
@Service
public class QualityInsightsService {

    private final TestExecutionRepository executionRepository;
    private final AnalyticsService analyticsService;

    public QualityInsightsService(
            TestExecutionRepository executionRepository,
            AnalyticsService analyticsService
    ) {
        this.executionRepository = executionRepository;
        this.analyticsService = analyticsService;
    }

    @Transactional(readOnly = true)
    public ProjectInsightsResponse generateInsights(UUID projectId) {
        ProjectAnalyticsResponse analytics = analyticsService.getProjectAnalytics(projectId);
        List<FlakyTestSummary> flakyAndFailing = analyzeTestStability(projectId);
        List<InsightRecommendation> recommendations = new ArrayList<>();

        // Rule 1: Flaky tests (oscillating PASS <-> FAIL)
        for (FlakyTestSummary t : flakyAndFailing) {
            if (t.statusFlips() >= 2) {
                recommendations.add(new InsightRecommendation(
                        "FLAKY_TEST",
                        "HIGH",
                        "Flaky test detected: " + t.caseKey(),
                        String.format(
                                "%s flipped between PASS and FAIL %d times across %d runs (flakiness score %.2f).",
                                t.caseKey(), t.statusFlips(), t.totalRuns(), t.flakinessScore()
                        ),
                        "Investigate timing waits, shared test data, or environment instability; isolate before release gating.",
                        Map.of(
                                "testCaseId", t.testCaseId().toString(),
                                "caseKey", t.caseKey(),
                                "statusFlips", t.statusFlips(),
                                "flakinessScore", t.flakinessScore()
                        )
                ));
            } else if (t.failCount() >= 2) {
                recommendations.add(new InsightRecommendation(
                        "REPEATED_FAILURE",
                        "MEDIUM",
                        "Repeatedly failing test: " + t.caseKey(),
                        String.format(
                                "%s failed %d out of %d recorded executions without passing-oscillation.",
                                t.caseKey(), t.failCount(), t.totalRuns()
                        ),
                        "Verify if this represents an unresolved product defect or an outdated test expectation.",
                        Map.of(
                                "testCaseId", t.testCaseId().toString(),
                                "caseKey", t.caseKey(),
                                "failCount", t.failCount(),
                                "totalRuns", t.totalRuns()
                        )
                ));
            }
        }

        // Rule 2: Modules with concentrated defects
        if (analytics.totalDefects() >= 2 && !analytics.defectsByModule().isEmpty()) {
            ModuleDefectCount top = analytics.defectsByModule().getFirst();
            double sharePct = (top.count() * 100.0) / analytics.totalDefects();
            if (top.count() >= 2 && sharePct >= 40.0) {
                recommendations.add(new InsightRecommendation(
                        "DEFECT_HOTSPOT",
                        "HIGH",
                        "High defect concentration in module: " + top.moduleName(),
                        String.format(
                                "Module '%s' accounts for %d of %d defects (%.1f%%).",
                                top.moduleName(), top.count(), analytics.totalDefects(), sharePct
                        ),
                        "Prioritize regression coverage, code review, and targeted refactoring for this module.",
                        Map.of(
                                "moduleName", top.moduleName(),
                                "defectCount", top.count(),
                                "totalDefects", analytics.totalDefects(),
                                "sharePercent", Math.round(sharePct * 10.0) / 10.0
                        )
                ));
            }
        }

        // Rule 3: Rising failure rate between recent cycles
        List<CycleTrendPoint> trends = analytics.historicalTrends();
        if (trends.size() >= 2) {
            CycleTrendPoint prev = trends.get(trends.size() - 2);
            CycleTrendPoint latest = trends.getLast();
            double delta = latest.failureRatePercent() - prev.failureRatePercent();
            if (delta >= 10.0) {
                recommendations.add(new InsightRecommendation(
                        "RISING_FAILURE_RATE",
                        "CRITICAL",
                        "Failure rate rising in latest cycle",
                        String.format(
                                "Failure rate increased by +%.1f percentage points from '%s' (%.1f%%) to '%s' (%.1f%%).",
                                delta, prev.cycleName(), prev.failureRatePercent(),
                                latest.cycleName(), latest.failureRatePercent()
                        ),
                        "Compare recent commits and environment changes introduced between these two cycles before sign-off.",
                        Map.of(
                                "previousCycle", prev.cycleName(),
                                "latestCycle", latest.cycleName(),
                                "deltaPercent", Math.round(delta * 10.0) / 10.0
                        )
                ));
            }
        }

        // Rule 4: Empty state guidance
        if (analytics.totalExecutions() == 0) {
            recommendations.add(new InsightRecommendation(
                    "GETTING_STARTED",
                    "INFO",
                    "No execution data recorded yet",
                    "TestPilot needs at least one executed test cycle or Playwright run to compute stability trends.",
                    "Create a test cycle and log results (or connect Playwright via X-API-Key) to unlock automated insights.",
                    Map.of("totalTestCases", analytics.totalTestCases())
            ));
        }

        return new ProjectInsightsResponse(projectId, flakyAndFailing, recommendations);
    }

    private List<FlakyTestSummary> analyzeTestStability(UUID projectId) {
        Map<UUID, CaseStabilityAccumulator> map = new LinkedHashMap<>();
        for (Object[] row : executionRepository.findAllStatusesOrderedForInsights(projectId)) {
            UUID caseId = (UUID) row[0];
            String caseKey = (String) row[1];
            String title = (String) row[2];
            ExecutionStatus status = (ExecutionStatus) row[3];
            map.computeIfAbsent(caseId, id -> new CaseStabilityAccumulator(id, caseKey, title)).record(status);
        }

        return map.values().stream()
                .filter(acc -> acc.failCount >= 2 || acc.statusFlips >= 2)
                .map(CaseStabilityAccumulator::toSummary)
                .sorted(Comparator.comparingDouble(FlakyTestSummary::flakinessScore)
                        .thenComparingInt(FlakyTestSummary::failCount)
                        .reversed())
                .toList();
    }

    private static final class CaseStabilityAccumulator {
        final UUID id;
        final String caseKey;
        final String title;
        int totalRuns;
        int failCount;
        int statusFlips;
        ExecutionStatus lastBinaryStatus;

        CaseStabilityAccumulator(UUID id, String caseKey, String title) {
            this.id = id;
            this.caseKey = caseKey;
            this.title = title;
        }

        void record(ExecutionStatus status) {
            totalRuns++;
            if (status == ExecutionStatus.FAIL) {
                failCount++;
            }
            if (status == ExecutionStatus.PASS || status == ExecutionStatus.FAIL) {
                if (lastBinaryStatus != null && lastBinaryStatus != status) {
                    statusFlips++;
                }
                lastBinaryStatus = status;
            }
        }

        FlakyTestSummary toSummary() {
            double score = totalRuns <= 1 ? 0.0 : Math.round(((double) statusFlips / (totalRuns - 1)) * 100.0) / 100.0;
            return new FlakyTestSummary(id, caseKey, title, totalRuns, failCount, statusFlips, score);
        }
    }
}
