package com.testpilot.execution.dto;

import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.entity.TestCycleStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ExecutionDtos {

    private ExecutionDtos() {
    }

    public record CreateTestCycleRequest(
            @NotBlank(message = "Cycle name is required")
            @Size(min = 2, max = 150)
            String name,
            String description,
            @Size(max = 80)
            String environment,
            LocalDate startDate,
            LocalDate endDate,
            List<UUID> suiteIds
    ) {
    }

    public record UpdateTestCycleRequest(
            @NotBlank(message = "Cycle name is required")
            @Size(min = 2, max = 150)
            String name,
            String description,
            @Size(max = 80)
            String environment,
            TestCycleStatus status,
            LocalDate startDate,
            LocalDate endDate,
            List<UUID> suiteIds,
            Long version
    ) {
    }

    public record RecordExecutionRequest(
            @NotNull(message = "testCaseId is required")
            UUID testCaseId,
            UUID suiteId,
            @NotNull(message = "status is required")
            ExecutionStatus status,
            String actualResult,
            String comments,
            @Min(value = 0, message = "durationMs cannot be negative")
            Long durationMs
    ) {
    }

    public record CycleSuiteRef(UUID id, String name) {
    }

    public record TestCycleResponse(
            UUID id,
            UUID projectId,
            String name,
            String description,
            String environment,
            TestCycleStatus status,
            LocalDate startDate,
            LocalDate endDate,
            List<CycleSuiteRef> suites,
            Map<String, Long> statusCounts,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
    }

    public record TestExecutionResponse(
            UUID id,
            UUID projectId,
            UUID cycleId,
            String cycleName,
            UUID testCaseId,
            String caseKey,
            String testCaseTitle,
            int testCaseVersion,
            UUID suiteId,
            String suiteName,
            UUID automationRunId,
            int attemptNumber,
            ExecutionStatus status,
            String actualResult,
            String comments,
            Long durationMs,
            UUID executedById,
            String executedByName,
            Instant executedAt
    ) {
    }
}
