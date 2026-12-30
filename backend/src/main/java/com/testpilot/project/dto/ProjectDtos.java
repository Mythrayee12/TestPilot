package com.testpilot.project.dto;

import com.testpilot.project.entity.ProjectRole;
import com.testpilot.project.entity.ProjectStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record CreateProjectRequest(
            @NotBlank(message = "Project key is required")
            @Pattern(regexp = "^[A-Z][A-Z0-9]{1,15}$", message = "Project key must start with an uppercase letter and contain 2-16 uppercase letters/digits")
            String projectKey,

            @NotBlank(message = "Project name is required")
            @Size(min = 2, max = 150)
            String name,

            @Size(max = 2000)
            String description
    ) {
    }

    public record UpdateProjectRequest(
            @NotBlank(message = "Project name is required")
            @Size(min = 2, max = 150)
            String name,

            @Size(max = 2000)
            String description,

            Long version
    ) {
    }

    public record TransferOwnershipRequest(
            @NotNull(message = "New owner userId is required")
            UUID newOwnerId
    ) {
    }

    public record AddProjectMemberRequest(
            @NotNull(message = "userId is required")
            UUID userId,

            @NotNull(message = "projectRole is required")
            ProjectRole projectRole
    ) {
    }

    public record UpdateProjectMemberRoleRequest(
            @NotNull(message = "projectRole is required")
            ProjectRole projectRole
    ) {
    }

    public record CreateModuleRequest(
            @NotBlank(message = "Module name is required")
            @Size(min = 2, max = 100)
            String name,

            @Size(max = 500)
            String description
    ) {
    }

    public record ProjectResponse(
            UUID id,
            String projectKey,
            String name,
            String description,
            UUID ownerId,
            String ownerName,
            String ownerUsername,
            ProjectStatus status,
            Instant archivedAt,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
    }

    public record ProjectMemberResponse(
            UUID id,
            UUID userId,
            String username,
            String email,
            String fullName,
            ProjectRole projectRole,
            Instant joinedAt
    ) {
    }

    public record ProjectModuleResponse(
            UUID id,
            UUID projectId,
            String name,
            String slug,
            String description,
            Instant createdAt
    ) {
    }
}
