package com.testpilot.project.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.project.dto.ProjectDtos.AddProjectMemberRequest;
import com.testpilot.project.dto.ProjectDtos.CreateModuleRequest;
import com.testpilot.project.dto.ProjectDtos.CreateProjectRequest;
import com.testpilot.project.dto.ProjectDtos.ProjectMemberResponse;
import com.testpilot.project.dto.ProjectDtos.ProjectModuleResponse;
import com.testpilot.project.dto.ProjectDtos.ProjectResponse;
import com.testpilot.project.dto.ProjectDtos.UpdateProjectRequest;
import com.testpilot.project.entity.Project;
import com.testpilot.project.entity.ProjectMember;
import com.testpilot.project.entity.ProjectModule;
import com.testpilot.project.entity.ProjectRole;
import com.testpilot.project.entity.ProjectStatus;
import com.testpilot.project.repository.ProjectMemberRepository;
import com.testpilot.project.repository.ProjectModuleRepository;
import com.testpilot.project.repository.ProjectRepository;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectModuleRepository projectModuleRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            ProjectModuleRepository projectModuleRepository,
            UserRepository userRepository,
            AuditService auditService,
            JdbcTemplate jdbcTemplate
    ) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.projectModuleRepository = projectModuleRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public ProjectResponse createProject(CreateProjectRequest request, UserPrincipal actor) {
        String key = request.projectKey().trim().toUpperCase(Locale.ROOT);
        if (projectRepository.existsByProjectKeyIgnoreCase(key)) {
            throw new ConflictException("Project key '" + key + "' already exists");
        }

        User owner = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        Project project = projectRepository.save(new Project(
                key,
                request.name().trim(),
                trimNullable(request.description()),
                owner,
                owner.getId()
        ));

        projectMemberRepository.save(new ProjectMember(project, owner, ProjectRole.OWNER));

        auditService.record(
                project.getId(),
                actor.getId(),
                "PROJECT_CREATED",
                "PROJECT",
                project.getId().toString(),
                Map.of("projectKey", key, "name", project.getName())
        );

        return toResponse(project);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> listProjects(
            ProjectStatus status,
            String search,
            UserPrincipal actor,
            Pageable pageable
    ) {
        Page<Project> page = projectRepository.searchProjects(
                actor.getId(),
                actor.isAdmin(),
                status,
                search == null ? null : search.trim(),
                pageable
        );
        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(UUID projectId) {
        Project project = findProjectWithOwner(projectId);
        return toResponse(project);
    }

    @Transactional
    public ProjectResponse updateProject(UUID projectId, UpdateProjectRequest request, UserPrincipal actor) {
        Project project = findProjectWithOwner(projectId);
        ensureActive(project);
        if (request.version() != null && !Objects.equals(project.getVersion(), request.version())) {
            throw new ConflictException(
                    ErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    "Project was modified concurrently; reload and retry"
            );
        }

        project.setName(request.name().trim());
        project.setDescription(trimNullable(request.description()));
        Project saved = projectRepository.saveAndFlush(project);

        auditService.record(
                saved.getId(),
                actor.getId(),
                "PROJECT_UPDATED",
                "PROJECT",
                saved.getId().toString(),
                Map.of("name", saved.getName())
        );

        return toResponse(saved);
    }

    @Transactional
    public void deleteProject(UUID projectId, UserPrincipal actor) {
        Project project = findProjectWithOwner(projectId);
        String projectKey = project.getProjectKey();
        String projectName = project.getName();

        // Remove dependent records in strict FK-safe order (bulk SQL avoids loading large graphs into memory).
        jdbcTemplate.update("UPDATE audit_logs SET project_id = NULL WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM attachments WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM defects WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM test_executions WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM automation_runs WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM automation_clients WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM test_cycles WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM test_suites WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM test_cases WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM projects WHERE id = ?", projectId);

        auditService.record(
                null,
                actor.getId(),
                "PROJECT_DELETED",
                "PROJECT",
                projectId.toString(),
                Map.of("projectKey", projectKey, "name", projectName)
        );
    }

    @Transactional
    public ProjectResponse archiveProject(UUID projectId, UserPrincipal actor) {
        Project project = findProjectWithOwner(projectId);
        if (project.isArchived()) {
            throw new BusinessRuleException("Project is already archived");
        }
        project.archive(actor.getId(), Instant.now());
        Project saved = projectRepository.save(project);

        auditService.record(
                saved.getId(),
                actor.getId(),
                "PROJECT_ARCHIVED",
                "PROJECT",
                saved.getId().toString(),
                Map.of("projectKey", saved.getProjectKey())
        );
        return toResponse(saved);
    }

    @Transactional
    public ProjectResponse restoreProject(UUID projectId, UserPrincipal actor) {
        Project project = findProjectWithOwner(projectId);
        if (!project.isArchived()) {
            throw new BusinessRuleException("Project is not archived");
        }
        project.restore();
        Project saved = projectRepository.save(project);

        auditService.record(
                saved.getId(),
                actor.getId(),
                "PROJECT_RESTORED",
                "PROJECT",
                saved.getId().toString(),
                Map.of("projectKey", saved.getProjectKey())
        );
        return toResponse(saved);
    }

    @Transactional
    public ProjectResponse transferOwnership(UUID projectId, UUID newOwnerId, UserPrincipal actor) {
        Project project = findProjectWithOwner(projectId);
        User newOwner = userRepository.findById(newOwnerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + newOwnerId));
        if (!newOwner.isEnabled()) {
            throw new BusinessRuleException("Cannot transfer ownership to a disabled user");
        }

        UUID previousOwnerId = project.getOwner().getId();
        if (previousOwnerId.equals(newOwnerId)) {
            return toResponse(project);
        }

        // Demote previous owner to QA_LEAD if present, and promote new owner to OWNER.
        projectMemberRepository.findByProjectIdAndUserId(projectId, previousOwnerId).ifPresent(prev -> {
            prev.setProjectRole(ProjectRole.QA_LEAD);
            projectMemberRepository.save(prev);
        });

        ProjectMember newMember = projectMemberRepository.findByProjectIdAndUserId(projectId, newOwnerId)
                .orElseGet(() -> new ProjectMember(project, newOwner, ProjectRole.OWNER));
        newMember.setProjectRole(ProjectRole.OWNER);
        projectMemberRepository.save(newMember);

        project.setOwner(newOwner);
        Project saved = projectRepository.save(project);

        auditService.record(
                saved.getId(),
                actor.getId(),
                "PROJECT_OWNERSHIP_TRANSFERRED",
                "PROJECT",
                saved.getId().toString(),
                Map.of("previousOwnerId", previousOwnerId.toString(), "newOwnerId", newOwnerId.toString())
        );
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> listMembers(UUID projectId) {
        ensureProjectExists(projectId);
        return projectMemberRepository.findAllByProjectIdWithUser(projectId).stream()
                .map(this::toMemberResponse)
                .toList();
    }

    @Transactional
    public ProjectMemberResponse addMember(UUID projectId, AddProjectMemberRequest request, UserPrincipal actor) {
        Project project = findProjectWithOwner(projectId);
        ensureActive(project);
        if (request.projectRole() == ProjectRole.OWNER) {
            throw new BusinessRuleException("Use transfer-ownership endpoint to assign OWNER role");
        }
        if (projectMemberRepository.existsByProjectIdAndUserId(projectId, request.userId())) {
            throw new ConflictException("User is already a member of this project");
        }

        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + request.userId()));
        if (!user.isEnabled()) {
            throw new BusinessRuleException("Cannot add a disabled user to a project");
        }

        ProjectMember saved = projectMemberRepository.save(new ProjectMember(project, user, request.projectRole()));

        auditService.record(
                projectId,
                actor.getId(),
                "PROJECT_MEMBER_ADDED",
                "PROJECT_MEMBER",
                saved.getId().toString(),
                Map.of("userId", user.getId().toString(), "projectRole", saved.getProjectRole().name())
        );
        return toMemberResponse(saved);
    }

    @Transactional
    public ProjectMemberResponse updateMemberRole(
            UUID projectId,
            UUID userId,
            ProjectRole newRole,
            UserPrincipal actor
    ) {
        if (newRole == ProjectRole.OWNER) {
            throw new BusinessRuleException("Use transfer-ownership endpoint to assign OWNER role");
        }
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found for user: " + userId));
        if (member.getProjectRole() == ProjectRole.OWNER) {
            throw new BusinessRuleException("Cannot change the OWNER's role directly; transfer ownership first");
        }

        ProjectRole previousRole = member.getProjectRole();
        member.setProjectRole(newRole);
        ProjectMember saved = projectMemberRepository.save(member);

        auditService.record(
                projectId,
                actor.getId(),
                "PROJECT_MEMBER_ROLE_UPDATED",
                "PROJECT_MEMBER",
                saved.getId().toString(),
                Map.of("userId", userId.toString(), "oldRole", previousRole.name(), "newRole", newRole.name())
        );
        return toMemberResponse(saved);
    }

    @Transactional
    public void removeMember(UUID projectId, UUID userId, UserPrincipal actor) {
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found for user: " + userId));
        if (member.getProjectRole() == ProjectRole.OWNER) {
            throw new BusinessRuleException("Cannot remove the project OWNER; transfer ownership first");
        }
        projectMemberRepository.delete(member);

        auditService.record(
                projectId,
                actor.getId(),
                "PROJECT_MEMBER_REMOVED",
                "PROJECT_MEMBER",
                member.getId().toString(),
                Map.of("userId", userId.toString())
        );
    }

    @Transactional(readOnly = true)
    public List<ProjectModuleResponse> listModules(UUID projectId) {
        ensureProjectExists(projectId);
        return projectModuleRepository.findByProjectIdOrderByNameAsc(projectId).stream()
                .map(this::toModuleResponse)
                .toList();
    }

    @Transactional
    public ProjectModuleResponse createModule(UUID projectId, CreateModuleRequest request, UserPrincipal actor) {
        Project project = findProjectWithOwner(projectId);
        ensureActive(project);

        String name = request.name().trim();
        String slug = toSlug(name);
        if (projectModuleRepository.existsByProjectIdAndSlug(projectId, slug)) {
            throw new ConflictException("Module '" + name + "' already exists in this project");
        }

        ProjectModule saved = projectModuleRepository.save(new ProjectModule(
                project, name, slug, trimNullable(request.description())
        ));

        auditService.record(
                projectId,
                actor.getId(),
                "PROJECT_MODULE_CREATED",
                "PROJECT_MODULE",
                saved.getId().toString(),
                Map.of("name", name, "slug", slug)
        );
        return toModuleResponse(saved);
    }

    @Transactional(readOnly = true)
    public Project getActiveProjectOrThrow(UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
        ensureActive(project);
        return project;
    }

    @Transactional(readOnly = true)
    public void ensureProjectExists(UUID projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found: " + projectId);
        }
    }

    private Project findProjectWithOwner(UUID projectId) {
        return projectRepository.findByIdWithOwner(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
    }

    private void ensureActive(Project project) {
        if (project.isArchived()) {
            throw new BusinessRuleException("Project is archived and cannot be modified");
        }
    }

    private String toSlug(String name) {
        String slug = name.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        return slug.isEmpty() ? "module" : slug;
    }

    private String trimNullable(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ProjectResponse toResponse(Project p) {
        return new ProjectResponse(
                p.getId(),
                p.getProjectKey(),
                p.getName(),
                p.getDescription(),
                p.getOwner().getId(),
                p.getOwner().getFullName(),
                p.getOwner().getUsername(),
                p.getStatus(),
                p.getArchivedAt(),
                p.getCreatedAt(),
                p.getUpdatedAt(),
                p.getVersion()
        );
    }

    private ProjectMemberResponse toMemberResponse(ProjectMember m) {
        return new ProjectMemberResponse(
                m.getId(),
                m.getUser().getId(),
                m.getUser().getUsername(),
                m.getUser().getEmail(),
                m.getUser().getFullName(),
                m.getProjectRole(),
                m.getJoinedAt()
        );
    }

    private ProjectModuleResponse toModuleResponse(ProjectModule m) {
        return new ProjectModuleResponse(
                m.getId(),
                m.getProject().getId(),
                m.getName(),
                m.getSlug(),
                m.getDescription(),
                m.getCreatedAt()
        );
    }
}
