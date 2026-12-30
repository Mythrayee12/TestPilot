package com.testpilot.testcase.dto;

import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TestCaseDtos {

    private TestCaseDtos() {
    }

    public record TestStepRequest(
            @NotBlank(message = "Step action is required")
            String action,
            String testData,
            @NotBlank(message = "Expected result is required")
            String expectedResult
    ) {
    }

    public record CreateTestCaseRequest(
            UUID moduleId,
            @NotBlank(message = "Title is required")
            @Size(min = 2, max = 255)
            String title,
            String description,
            String preconditions,
            TestPriority priority,
            TestType testType,
            TestCaseStatus status,
            @Valid
            List<TestStepRequest> steps
    ) {
    }

    public record UpdateTestCaseRequest(
            UUID moduleId,
            @NotBlank(message = "Title is required")
            @Size(min = 2, max = 255)
            String title,
            String description,
            String preconditions,
            TestPriority priority,
            TestType testType,
            TestCaseStatus status,
            @Size(max = 500)
            String changeSummary,
            Long version,
            @Valid
            List<TestStepRequest> steps
    ) {
    }

    public record TestStepResponse(
            UUID id,
            int stepNumber,
            String action,
            String testData,
            String expectedResult
    ) {
    }

    public record TestCaseSummaryResponse(
            UUID id,
            UUID projectId,
            UUID moduleId,
            String moduleName,
            String caseKey,
            String title,
            TestPriority priority,
            TestType testType,
            TestCaseStatus status,
            int currentVersion,
            Instant updatedAt,
            Long version
    ) {
    }

    public record TestCaseDetailResponse(
            UUID id,
            UUID projectId,
            UUID moduleId,
            String moduleName,
            String caseKey,
            String title,
            String description,
            String preconditions,
            TestPriority priority,
            TestType testType,
            TestCaseStatus status,
            int currentVersion,
            List<TestStepResponse> steps,
            UUID createdBy,
            UUID updatedBy,
            Instant archivedAt,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
    }

    public record TestCaseVersionResponse(
            UUID id,
            int versionNumber,
            Map<String, Object> snapshot,
            String changeSummary,
            UUID createdBy,
            Instant createdAt
    ) {
    }
}
