package com.testpilot.analytics.service;

import com.testpilot.analytics.dto.AnalyticsDtos.CycleTrendPoint;
import com.testpilot.analytics.dto.AnalyticsDtos.ModuleDefectCount;
import com.testpilot.analytics.dto.AnalyticsDtos.ProjectAnalyticsResponse;
import com.testpilot.defect.entity.Defect;
import com.testpilot.defect.entity.DefectSeverity;
import com.testpilot.defect.entity.DefectStatus;
import com.testpilot.defect.repository.DefectRepository;
import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.repository.TestExecutionRepository;
import com.testpilot.project.service.ProjectService;
import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.repository.TestCaseRepository;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private final TestCaseRepository testCaseRepository;
    private final TestExecutionRepository executionRepository;
    private final DefectRepository defectRepository;
    private final ProjectService projectService;

    public AnalyticsService(
            TestCaseRepository testCaseRepository,
            TestExecutionRepository executionRepository,
            DefectRepository defectRepository,
            ProjectService projectService
    ) {
        this.testCaseRepository = testCaseRepository;
        this.executionRepository = executionRepository;
        this.defectRepository = defectRepository;
        this.projectService = projectService;
    }

    @Transactional(readOnly = true)
    public ProjectAnalyticsResponse getProjectAnalytics(UUID projectId) {
        projectService.ensureProjectExists(projectId);

        long totalCases = testCaseRepository.countByProjectId(projectId);
        long activeCases = testCaseRepository.countByProjectIdAndStatus(projectId, TestCaseStatus.ACTIVE);
        long archivedCases = testCaseRepository.countByProjectIdAndStatus(projectId, TestCaseStatus.ARCHIVED);

        Map<String, Long> execByStatus = new LinkedHashMap<>();
        for (ExecutionStatus status : ExecutionStatus.values()) {
            execByStatus.put(status.name(), 0L);
        }
        long totalExecutions = 0;
        for (Object[] row : executionRepository.countStatusesByProject(projectId)) {
            ExecutionStatus st = (ExecutionStatus) row[0];
            long count = (Long) row[1];
            execByStatus.put(st.name(), count);
            totalExecutions += count;
        }

        double passPct = roundPercent(execByStatus.getOrDefault("PASS", 0L), totalExecutions);
        double failPct = roundPercent(execByStatus.getOrDefault("FAIL", 0L), totalExecutions);

        Map<String, Long> defectsBySeverity = new LinkedHashMap<>();
        for (DefectSeverity sev : DefectSeverity.values()) {
            defectsBySeverity.put(sev.name(), 0L);
        }
        for (Object[] row : defectRepository.countBySeverity(projectId)) {
            defectsBySeverity.put(((DefectSeverity) row[0]).name(), (Long) row[1]);
        }

        Map<String, Long> defectsByStatus = new LinkedHashMap<>();
        for (DefectStatus st : DefectStatus.values()) {
            defectsByStatus.put(st.name(), 0L);
        }
        for (Object[] row : defectRepository.countByStatus(projectId)) {
            defectsByStatus.put(((DefectStatus) row[0]).name(), (Long) row[1]);
        }

        long totalDefects = defectRepository.countByProjectId(projectId);
        List<Defect> resolvedList = defectRepository.findResolvedDefects(projectId);
        Double avgResolutionHours = null;
        if (!resolvedList.isEmpty()) {
            double totalMinutes = 0;
            for (Defect d : resolvedList) {
                totalMinutes += Duration.between(d.getCreatedAt(), d.getResolvedAt()).toMinutes();
            }
            avgResolutionHours = Math.round((totalMinutes / resolvedList.size() / 60.0) * 100.0) / 100.0;
        }

        List<ModuleDefectCount> byModule = defectRepository.countByModule(projectId).stream()
                .map(row -> new ModuleDefectCount((String) row[0], (Long) row[1]))
                .toList();

        List<CycleTrendPoint> trends = buildTrends(projectId);

        return new ProjectAnalyticsResponse(
                projectId,
                totalCases,
                activeCases,
                archivedCases,
                totalExecutions,
                execByStatus,
                passPct,
                failPct,
                totalDefects,
                defectsBySeverity,
                defectsByStatus,
                resolvedList.size(),
                avgResolutionHours,
                byModule,
                trends
        );
    }

    /**
     * Generates a CSV report with formula-injection protection (escapes cells starting with =, +, -, @).
     */
    @Transactional(readOnly = true)
    public byte[] exportCsvReport(UUID projectId) {
        ProjectAnalyticsResponse a = getProjectAnalytics(projectId);
        StringBuilder sb = new StringBuilder();
        sb.append("Section,Metric,Value\n");
        appendCsvRow(sb, "TestCases", "Total", a.totalTestCases());
        appendCsvRow(sb, "TestCases", "Active", a.activeTestCases());
        appendCsvRow(sb, "TestCases", "Archived", a.archivedTestCases());
        appendCsvRow(sb, "Executions", "Total", a.totalExecutions());
        appendCsvRow(sb, "Executions", "PassPercentage", a.passPercentage());
        appendCsvRow(sb, "Executions", "FailurePercentage", a.failurePercentage());
        a.executionsByStatus().forEach((k, v) -> appendCsvRow(sb, "ExecutionStatus", k, v));
        appendCsvRow(sb, "Defects", "Total", a.totalDefects());
        appendCsvRow(sb, "Defects", "Resolved", a.resolvedDefects());
        appendCsvRow(sb, "Defects", "AvgResolutionHours", a.avgResolutionHours() == null ? "N/A" : a.avgResolutionHours());
        a.defectsBySeverity().forEach((k, v) -> appendCsvRow(sb, "DefectSeverity", k, v));
        a.defectsByModule().forEach(m -> appendCsvRow(sb, "DefectModule", m.moduleName(), m.count()));
        for (CycleTrendPoint t : a.historicalTrends()) {
            appendCsvRow(sb, "CycleTrend", t.cycleName() + " (Pass%)", t.passRatePercent());
            appendCsvRow(sb, "CycleTrend", t.cycleName() + " (Fail%)", t.failureRatePercent());
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private List<CycleTrendPoint> buildTrends(UUID projectId) {
        Map<UUID, TrendAccumulator> map = new LinkedHashMap<>();
        for (Object[] row : executionRepository.countCycleStatusTrends(projectId)) {
            UUID cycleId = (UUID) row[0];
            String cycleName = (String) row[1];
            LocalDate startDate = (LocalDate) row[2];
            ExecutionStatus status = (ExecutionStatus) row[3];
            long count = (Long) row[4];

            TrendAccumulator acc = map.computeIfAbsent(
                    cycleId, id -> new TrendAccumulator(cycleId, cycleName, startDate)
            );
            acc.add(status, count);
        }
        List<CycleTrendPoint> points = new ArrayList<>();
        for (TrendAccumulator acc : map.values()) {
            points.add(acc.toPoint());
        }
        return points;
    }

    private void appendCsvRow(StringBuilder sb, String section, String metric, Object value) {
        sb.append(csvEscape(section)).append(',')
                .append(csvEscape(metric)).append(',')
                .append(csvEscape(String.valueOf(value))).append('\n');
    }

    private String csvEscape(String raw) {
        String safe = raw == null ? "" : raw;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private double roundPercent(long part, long total) {
        if (total == 0) {
            return 0.0;
        }
        return Math.round((part * 10000.0) / total) / 100.0;
    }

    private static final class TrendAccumulator {
        final UUID cycleId;
        final String cycleName;
        final LocalDate startDate;
        long total;
        long passed;
        long failed;
        long blocked;
        long skipped;

        TrendAccumulator(UUID cycleId, String cycleName, LocalDate startDate) {
            this.cycleId = cycleId;
            this.cycleName = cycleName;
            this.startDate = startDate;
        }

        void add(ExecutionStatus status, long count) {
            total += count;
            switch (status) {
                case PASS -> passed += count;
                case FAIL -> failed += count;
                case BLOCKED -> blocked += count;
                case SKIPPED -> skipped += count;
                default -> {
                }
            }
        }

        CycleTrendPoint toPoint() {
            double passPct = total == 0 ? 0.0 : Math.round((passed * 10000.0) / total) / 100.0;
            double failPct = total == 0 ? 0.0 : Math.round((failed * 10000.0) / total) / 100.0;
            return new CycleTrendPoint(cycleId, cycleName, startDate, total, passed, failed, blocked, skipped, passPct, failPct);
        }
    }
}
