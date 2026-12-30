package com.testpilot.testsuite.dto;

import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestType;
import com.testpilot.testsuite.entity.TestSuiteStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TestSuiteDtos {

    private TestSuiteDtos() {
    }

    public record CreateTestSuiteRequest(
            @NotBlank(message = "Suite name is required")
            @Size(min = 2, max = 150)
            String name,
            String description,
            UUID assigneeId
    ) {
    }

    public record UpdateTestSuiteRequest(
            @NotBlank(message = "Suite name is required")
            @Size(min = 2, max = 150)
            String name,
            String description,
            UUID assigneeId,
            Long version
    ) {
    }

    public record AddSuiteCaseRequest(
            @NotNull(message = "testCaseId is required")
            UUID testCaseId
    ) {
    }

    public record ReorderSuiteCasesRequest(
            @NotEmpty(message = "orderedTestCaseIds is required")
            List<UUID> orderedTestCaseIds
    ) {
    }

    public record SuiteCaseItemResponse(
            UUID testCaseId,
            String caseKey,
            String title,
            String moduleName,
            TestPriority priority,
            TestType testType,
            TestCaseStatus status,
            int displayOrder
    ) {
    }

    public record TestSuiteSummaryResponse(
            UUID id,
            UUID projectId,
            String name,
            String description,
            UUID assigneeId,
            String assigneeName,
            TestSuiteStatus status,
            long testCaseCount,
            Instant updatedAt,
            Long version
    ) {
    }

    public record TestSuiteDetailResponse(
            UUID id,
            UUID projectId,
            String name,
            String description,
            UUID assigneeId,
            String assigneeName,
            TestSuiteStatus status,
            List<SuiteCaseItemResponse> testCases,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
    }
}
