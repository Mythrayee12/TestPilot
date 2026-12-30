package com.testpilot.defect.dto;

import com.testpilot.defect.entity.DefectSeverity;
import com.testpilot.defect.entity.DefectStatus;
import com.testpilot.testcase.entity.TestPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public final class DefectDtos {

    private DefectDtos() {
    }

    public record CreateDefectRequest(
            @NotBlank(message = "Defect title is required")
            @Size(min = 2, max = 255)
            String title,
            @NotBlank(message = "Defect description is required")
            String description,
            @NotNull(message = "Severity is required")
            DefectSeverity severity,
            @NotNull(message = "Priority is required")
            TestPriority priority,
            UUID moduleId,
            UUID sourceExecutionId,
            UUID testCaseId,
            UUID assigneeId
    ) {
    }

    public record UpdateDefectRequest(
            @NotBlank(message = "Defect title is required")
            @Size(min = 2, max = 255)
            String title,
            @NotBlank(message = "Defect description is required")
            String description,
            @NotNull(message = "Severity is required")
            DefectSeverity severity,
            @NotNull(message = "Priority is required")
            TestPriority priority,
            UUID moduleId,
            UUID assigneeId,
            Long version
    ) {
    }

    public record TransitionDefectStatusRequest(
            @NotNull(message = "Target status is required")
            DefectStatus status,
            @Size(max = 500)
            String reason
    ) {
    }

    public record AddDefectCommentRequest(
            @NotBlank(message = "Comment body is required")
            @Size(max = 4000)
            String body
    ) {
    }

    public record DefectResponse(
            UUID id,
            UUID projectId,
            UUID moduleId,
            String moduleName,
            String defectKey,
            String title,
            String description,
            DefectSeverity severity,
            TestPriority priority,
            DefectStatus status,
            Set<DefectStatus> allowedNextStates,
            UUID sourceExecutionId,
            UUID testCaseId,
            String testCaseKey,
            UUID reporterId,
            String reporterName,
            UUID assigneeId,
            String assigneeName,
            int reopenCount,
            Instant resolvedAt,
            Instant closedAt,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
    }

    public record DefectCommentResponse(
            UUID id,
            UUID authorId,
            String authorName,
            String body,
            Instant createdAt
    ) {
    }

    public record DefectHistoryResponse(
            UUID id,
            UUID changedById,
            String changedByName,
            String fieldName,
            String oldValue,
            String newValue,
            String reason,
            Instant changedAt
    ) {
    }
}
