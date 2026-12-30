package com.testpilot.project.controller;

import com.testpilot.common.dto.PageResponse;
import com.testpilot.project.dto.ProjectDtos.AddProjectMemberRequest;
import com.testpilot.project.dto.ProjectDtos.CreateModuleRequest;
import com.testpilot.project.dto.ProjectDtos.CreateProjectRequest;
import com.testpilot.project.dto.ProjectDtos.ProjectMemberResponse;
import com.testpilot.project.dto.ProjectDtos.ProjectModuleResponse;
import com.testpilot.project.dto.ProjectDtos.ProjectResponse;
import com.testpilot.project.dto.ProjectDtos.TransferOwnershipRequest;
import com.testpilot.project.dto.ProjectDtos.UpdateProjectMemberRoleRequest;
import com.testpilot.project.dto.ProjectDtos.UpdateProjectRequest;
import com.testpilot.project.entity.ProjectStatus;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "Projects", description = "Project lifecycle, members, ownership, and modules")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'QA_ENGINEER')")
    @Operation(summary = "Create a new project")
    public ResponseEntity<ProjectResponse> createProject(
            @Valid @RequestBody CreateProjectRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createProject(request, principal));
    }

    @GetMapping
    @Operation(summary = "List projects accessible to the authenticated user")
    public ResponseEntity<PageResponse<ProjectResponse>> listProjects(
            @RequestParam(required = false) ProjectStatus status,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal UserPrincipal principal,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ResponseEntity.ok(projectService.listProjects(status, search, principal, pageable));
    }

    @GetMapping("/{projectId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get project details")
    public ResponseEntity<ProjectResponse> getProject(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectService.getProject(projectId));
    }

    @PutMapping("/{projectId}")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Update project details")
    public ResponseEntity<ProjectResponse> updateProject(
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdateProjectRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(projectService.updateProject(projectId, request, principal));
    }

    @DeleteMapping("/{projectId}")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Permanently delete a project and all its associated records (OWNER/QA_LEAD/ADMIN)")
    public ResponseEntity<Void> deleteProject(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        projectService.deleteProject(projectId, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{projectId}/archive")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Archive a project (soft delete)")
    public ResponseEntity<ProjectResponse> archiveProject(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(projectService.archiveProject(projectId, principal));
    }

    @PostMapping("/{projectId}/restore")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Restore an archived project")
    public ResponseEntity<ProjectResponse> restoreProject(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(projectService.restoreProject(projectId, principal));
    }

    @PostMapping("/{projectId}/transfer-ownership")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Transfer project ownership to another user")
    public ResponseEntity<ProjectResponse> transferOwnership(
            @PathVariable UUID projectId,
            @Valid @RequestBody TransferOwnershipRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(projectService.transferOwnership(projectId, request.newOwnerId(), principal));
    }

    @GetMapping("/{projectId}/members")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List project members")
    public ResponseEntity<List<ProjectMemberResponse>> listMembers(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectService.listMembers(projectId));
    }

    @PostMapping("/{projectId}/members")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Add a member to a project")
    public ResponseEntity<ProjectMemberResponse> addMember(
            @PathVariable UUID projectId,
            @Valid @RequestBody AddProjectMemberRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.addMember(projectId, request, principal));
    }

    @PatchMapping("/{projectId}/members/{userId}")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Update a project member's role")
    public ResponseEntity<ProjectMemberResponse> updateMemberRole(
            @PathVariable UUID projectId,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateProjectMemberRoleRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(projectService.updateMemberRole(projectId, userId, request.projectRole(), principal));
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Remove a member from a project")
    public ResponseEntity<Void> removeMember(
            @PathVariable UUID projectId,
            @PathVariable UUID userId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        projectService.removeMember(projectId, userId, principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/modules")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List normalized project modules")
    public ResponseEntity<List<ProjectModuleResponse>> listModules(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectService.listModules(projectId));
    }

    @PostMapping("/{projectId}/modules")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Create a normalized project module")
    public ResponseEntity<ProjectModuleResponse> createModule(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateModuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createModule(projectId, request, principal));
    }
}
