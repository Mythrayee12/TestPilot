package com.testpilot.insights.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.testpilot.analytics.dto.AnalyticsDtos.CycleTrendPoint;
import com.testpilot.analytics.dto.AnalyticsDtos.ModuleDefectCount;
import com.testpilot.analytics.dto.AnalyticsDtos.ProjectAnalyticsResponse;
import com.testpilot.analytics.service.AnalyticsService;
import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.repository.TestExecutionRepository;
import com.testpilot.insights.dto.InsightsDtos.ProjectInsightsResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class QualityInsightsServiceTest {

    @Mock
    private TestExecutionRepository executionRepository;
    @Mock
    private AnalyticsService analyticsService;

    @InjectMocks
    private QualityInsightsService insightsService;

    @Test
    void detectsFlakyTestDefectHotspotAndRisingFailureRate() {
        UUID projectId = UUID.randomUUID();
        UUID tcId = UUID.randomUUID();

        ProjectAnalyticsResponse analytics = new ProjectAnalyticsResponse(
                projectId,
                5, 5, 0,
                10, Map.of("PASS", 5L, "FAIL", 5L),
                50.0, 50.0,
                5, Map.of("HIGH", 5L), Map.of("OPEN", 5L),
                0, null,
                List.of(new ModuleDefectCount("Payments", 4), new ModuleDefectCount("Auth", 1)),
                List.of(
                        new CycleTrendPoint(UUID.randomUUID(), "Cycle 1", LocalDate.now().minusDays(7), 10, 9, 1, 0, 0, 90.0, 10.0),
                        new CycleTrendPoint(UUID.randomUUID(), "Cycle 2", LocalDate.now(), 10, 5, 5, 0, 0, 50.0, 50.0)
                )
        );

        when(analyticsService.getProjectAnalytics(projectId)).thenReturn(analytics);
        when(executionRepository.findAllStatusesOrderedForInsights(projectId)).thenReturn(List.of(
                new Object[]{tcId, "TP-TC-001", "Checkout", ExecutionStatus.PASS, Instant.now().minusSeconds(40)},
                new Object[]{tcId, "TP-TC-001", "Checkout", ExecutionStatus.FAIL, Instant.now().minusSeconds(30)},
                new Object[]{tcId, "TP-TC-001", "Checkout", ExecutionStatus.PASS, Instant.now().minusSeconds(20)},
                new Object[]{tcId, "TP-TC-001", "Checkout", ExecutionStatus.FAIL, Instant.now().minusSeconds(10)}
        ));

        ProjectInsightsResponse result = insightsService.generateInsights(projectId);

        assertThat(result.repeatedlyFailingAndFlakyTests()).hasSize(1);
        assertThat(result.repeatedlyFailingAndFlakyTests().getFirst().statusFlips()).isEqualTo(3);
        assertThat(result.recommendations())
                .extracting("category")
                .contains("FLAKY_TEST", "DEFECT_HOTSPOT", "RISING_FAILURE_RATE");
    }

    @Test
    void returnsGettingStartedInsightWhenDatabaseIsEmpty() {
        UUID projectId = UUID.randomUUID();
        ProjectAnalyticsResponse empty = new ProjectAnalyticsResponse(
                projectId, 0, 0, 0, 0, Map.of(), 0.0, 0.0, 0, Map.of(), Map.of(), 0, null, List.of(), List.of()
        );
        when(analyticsService.getProjectAnalytics(projectId)).thenReturn(empty);
        when(executionRepository.findAllStatusesOrderedForInsights(projectId)).thenReturn(List.of());

        ProjectInsightsResponse result = insightsService.generateInsights(projectId);

        assertThat(result.repeatedlyFailingAndFlakyTests()).isEmpty();
        assertThat(result.recommendations()).extracting("category").containsExactly("GETTING_STARTED");
    }
}
