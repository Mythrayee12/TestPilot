package com.testpilot.automation.dto;

import com.testpilot.execution.entity.ExecutionStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AutomationDtos {

    private AutomationDtos() {
    }

    public record CreateAutomationClientRequest(
            @NotBlank(message = "Client name is required")
            @Size(min = 2, max = 120)
            String name,
            Instant expiresAt
    ) {
    }

    public record AutomationClientResponse(
            UUID id,
            UUID projectId,
            String name,
            String apiKeyPrefix,
            boolean enabled,
            Instant lastUsedAt,
            Instant expiresAt,
            Instant createdAt
    ) {
    }

    public record AutomationClientCreatedResponse(
            AutomationClientResponse client,
            String apiKey
    ) {
    }

    public record AutomationTestResultItem(
            UUID testCaseId,
            String caseKey,
            @NotNull(message = "Execution status is required")
            ExecutionStatus status,
            String actualResult,
            String comments,
            @Min(0)
            Long durationMs
    ) {
    }

    public record IngestAutomationRunRequest(
            @NotBlank(message = "projectKey or projectId must be provided")
            String projectKey,
            UUID cycleId,
            @NotBlank(message = "externalRunId is required for idempotency")
            @Size(max = 200)
            String externalRunId,
            @Size(max = 40)
            String sourceFramework,
            @Size(max = 150)
            String branch,
            @Size(max = 64)
            String commitSha,
            @Size(max = 80)
            String environment,
            Map<String, Object> runnerMetadata,
            @NotEmpty(message = "results must not be empty")
            @Valid
            List<AutomationTestResultItem> results
    ) {
    }

    public record RejectedResultDetail(
            int index,
            String reference,
            String reason
    ) {
    }

    public record AutomationRunResponse(
            UUID id,
            UUID projectId,
            UUID cycleId,
            String externalRunId,
            String sourceFramework,
            String branch,
            String commitSha,
            String environment,
            int totalCount,
            int passedCount,
            int failedCount,
            int skippedCount,
            long durationMs,
            int acceptedCount,
            List<RejectedResultDetail> rejectedResults,
            Instant receivedAt
    ) {
    }
}
