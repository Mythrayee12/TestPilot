package com.testpilot.organization.dto;

import com.testpilot.organization.entity.OrganizationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class OrganizationDtos {

    private OrganizationDtos() {
    }

    public record CreateOrganizationRequest(
            @NotBlank(message = "Organization name is required")
            @Size(min = 2, max = 150)
            String name,
            @NotBlank(message = "Slug is required")
            @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,78}[a-z0-9]$", message = "Slug must be lowercase letters, digits, or hyphens")
            String slug
    ) {
    }

    public record UpdateOrganizationStatusRequest(
            @NotNull(message = "Status is required")
            OrganizationStatus status
    ) {
    }

    public record OrganizationResponse(
            UUID id,
            String name,
            String slug,
            OrganizationStatus status,
            long userCount,
            long projectCount,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
