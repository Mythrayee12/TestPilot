package com.testpilot.defect.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.defect.dto.DefectDtos.AddDefectCommentRequest;
import com.testpilot.defect.dto.DefectDtos.CreateDefectRequest;
import com.testpilot.defect.dto.DefectDtos.DefectCommentResponse;
import com.testpilot.defect.dto.DefectDtos.DefectHistoryResponse;
import com.testpilot.defect.dto.DefectDtos.DefectResponse;
import com.testpilot.defect.dto.DefectDtos.TransitionDefectStatusRequest;
import com.testpilot.defect.dto.DefectDtos.UpdateDefectRequest;
import com.testpilot.defect.entity.Defect;
import com.testpilot.defect.entity.DefectComment;
import com.testpilot.defect.entity.DefectHistory;
import com.testpilot.defect.entity.DefectSeverity;
import com.testpilot.defect.entity.DefectStatus;
import com.testpilot.defect.repository.DefectCommentRepository;
import com.testpilot.defect.repository.DefectHistoryRepository;
import com.testpilot.defect.repository.DefectRepository;
import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.entity.TestExecution;
import com.testpilot.execution.repository.TestExecutionRepository;
import com.testpilot.project.entity.Project;
import com.testpilot.project.entity.ProjectModule;
import com.testpilot.project.repository.ProjectModuleRepository;
import com.testpilot.project.repository.ProjectRepository;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.repository.TestCaseRepository;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DefectService {

    private final DefectRepository defectRepository;
    private final DefectCommentRepository commentRepository;
    private final DefectHistoryRepository historyRepository;
    private final ProjectRepository projectRepository;
    private final ProjectModuleRepository moduleRepository;
    private final TestExecutionRepository executionRepository;
    private final TestCaseRepository testCaseRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public DefectService(
            DefectRepository defectRepository,
            DefectCommentRepository commentRepository,
            DefectHistoryRepository historyRepository,
            ProjectRepository projectRepository,
            ProjectModuleRepository moduleRepository,
            TestExecutionRepository executionRepository,
            TestCaseRepository testCaseRepository,
            UserRepository userRepository,
            ProjectService projectService,
            AuditService auditService
    ) {
        this.defectRepository = defectRepository;
        this.commentRepository = commentRepository;
        this.historyRepository = historyRepository;
        this.projectRepository = projectRepository;
        this.moduleRepository = moduleRepository;
        this.executionRepository = executionRepository;
        this.testCaseRepository = testCaseRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public DefectResponse createDefect(UUID projectId, CreateDefectRequest request, UserPrincipal actor) {
        Project project = projectService.getActiveProjectOrThrow(projectId);
        User reporter = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));
        User assignee = resolveUser(request.assigneeId());

        TestExecution sourceExecution = null;
        TestCase testCase = null;
        ProjectModule module = resolveModule(projectId, request.moduleId());

        if (request.sourceExecutionId() != null) {
            sourceExecution = executionRepository.findDetailByIdAndProjectId(request.sourceExecutionId(), projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Execution not found in project: " + request.sourceExecutionId()));
            if (sourceExecution.getStatus() != ExecutionStatus.FAIL && sourceExecution.getStatus() != ExecutionStatus.BLOCKED) {
                throw new BusinessRuleException("Defects can only be linked from FAIL or BLOCKED executions");
            }
            testCase = sourceExecution.getTestCase();
            if (module == null && testCase.getModule() != null) {
                module = testCase.getModule();
            }
        } else if (request.testCaseId() != null) {
            testCase = testCaseRepository.findDetailByIdAndProjectId(request.testCaseId(), projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Test case not found in project: " + request.testCaseId()));
            if (module == null && testCase.getModule() != null) {
                module = testCase.getModule();
            }
        }

        int seq = projectRepository.allocateNextDefectNumber(projectId);
        String defectKey = String.format("%s-DEF-%03d", project.getProjectKey(), seq);

        Defect saved = defectRepository.saveAndFlush(new Defect(
                project,
                module,
                defectKey,
                request.title().trim(),
                request.description().trim(),
                request.severity(),
                request.priority(),
                sourceExecution,
                testCase,
                reporter,
                assignee
        ));

        recordHistory(saved, reporter, "status", null, DefectStatus.OPEN.name(), "Defect reported");
        auditService.record(
                projectId,
                actor.getId(),
                "DEFECT_CREATED",
                "DEFECT",
                saved.getId().toString(),
                Map.of("defectKey", defectKey, "severity", saved.getSeverity().name())
        );

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<DefectResponse> listDefects(
            UUID projectId,
            DefectStatus status,
            DefectSeverity severity,
            TestPriority priority,
            UUID moduleId,
            UUID assigneeId,
            String search,
            Pageable pageable
    ) {
        projectService.ensureProjectExists(projectId);
        Page<UUID> idPage = defectRepository.findIdsByFilter(
                projectId, status, severity, priority, moduleId, assigneeId,
                search == null ? null : search.trim(), pageable
        );
        if (idPage.isEmpty()) {
            return PageResponse.from(Page.empty(pageable));
        }

        Map<UUID, Defect> byId = defectRepository.findAllDetailsByIdIn(idPage.getContent()).stream()
                .collect(Collectors.toMap(Defect::getId, Function.identity()));
        List<DefectResponse> ordered = idPage.getContent().stream()
                .map(byId::get)
                .map(this::toResponse)
                .toList();
        return PageResponse.from(new PageImpl<>(ordered, pageable, idPage.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public DefectResponse getDefect(UUID projectId, UUID defectId) {
        return toResponse(findDetail(projectId, defectId));
    }

    @Transactional
    public DefectResponse updateDefect(
            UUID projectId,
            UUID defectId,
            UpdateDefectRequest request,
            UserPrincipal actor
    ) {
        projectService.getActiveProjectOrThrow(projectId);
        Defect defect = findDetail(projectId, defectId);
        if (request.version() != null && !Objects.equals(defect.getVersion(), request.version())) {
            throw new ConflictException(
                    ErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    "Defect was modified concurrently; reload and retry"
            );
        }

        User actorUser = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        if (defect.getSeverity() != request.severity()) {
            recordHistory(defect, actorUser, "severity", defect.getSeverity().name(), request.severity().name(), null);
            defect.setSeverity(request.severity());
        }
        if (defect.getPriority() != request.priority()) {
            recordHistory(defect, actorUser, "priority", defect.getPriority().name(), request.priority().name(), null);
            defect.setPriority(request.priority());
        }

        User newAssignee = resolveUser(request.assigneeId());
        UUID oldAssigneeId = defect.getAssignee() == null ? null : defect.getAssignee().getId();
        UUID newAssigneeId = newAssignee == null ? null : newAssignee.getId();
        if (!Objects.equals(oldAssigneeId, newAssigneeId)) {
            recordHistory(
                    defect,
                    actorUser,
                    "assignee",
                    defect.getAssignee() == null ? null : defect.getAssignee().getUsername(),
                    newAssignee == null ? null : newAssignee.getUsername(),
                    null
            );
            defect.setAssignee(newAssignee);
        }

        defect.setModule(resolveModule(projectId, request.moduleId()));
        defect.setTitle(request.title().trim());
        defect.setDescription(request.description().trim());

        Defect saved = defectRepository.saveAndFlush(defect);
        return toResponse(saved);
    }

    @Transactional
    public DefectResponse transitionStatus(
            UUID projectId,
            UUID defectId,
            TransitionDefectStatusRequest request,
            UserPrincipal actor
    ) {
        projectService.getActiveProjectOrThrow(projectId);
        Defect defect = findDetail(projectId, defectId);
        DefectStatus current = defect.getStatus();
        DefectStatus next = request.status();

        if (!current.canTransitionTo(next)) {
            throw new BusinessRuleException(
                    "Invalid defect status transition from " + current + " to " + next
                            + ". Allowed: " + current.allowedNextStates()
            );
        }

        User actorUser = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        Instant now = Instant.now();
        defect.setStatus(next);
        if (next == DefectStatus.RESOLVED) {
            defect.setResolvedAt(now);
        } else if (next == DefectStatus.CLOSED) {
            defect.setClosedAt(now);
        } else if (next == DefectStatus.REOPENED) {
            defect.incrementReopenCount();
            defect.setResolvedAt(null);
            defect.setClosedAt(null);
        }

        Defect saved = defectRepository.saveAndFlush(defect);
        recordHistory(saved, actorUser, "status", current.name(), next.name(), trimNullable(request.reason()));

        auditService.record(
                projectId,
                actor.getId(),
                "DEFECT_STATUS_CHANGED",
                "DEFECT",
                saved.getId().toString(),
                Map.of("defectKey", saved.getDefectKey(), "from", current.name(), "to", next.name())
        );
        return toResponse(saved);
    }

    @Transactional
    public DefectCommentResponse addComment(
            UUID projectId,
            UUID defectId,
            AddDefectCommentRequest request,
            UserPrincipal actor
    ) {
        Defect defect = defectRepository.findByIdAndProjectId(defectId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Defect not found: " + defectId));
        User author = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));
        DefectComment saved = commentRepository.save(new DefectComment(defect, author, request.body().trim()));
        return new DefectCommentResponse(
                saved.getId(),
                author.getId(),
                author.getFullName(),
                saved.getBody(),
                saved.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<DefectCommentResponse> listComments(UUID projectId, UUID defectId) {
        ensureDefectExists(projectId, defectId);
        return commentRepository.findByDefectIdWithAuthor(defectId).stream()
                .map(c -> new DefectCommentResponse(
                        c.getId(),
                        c.getAuthor().getId(),
                        c.getAuthor().getFullName(),
                        c.getBody(),
                        c.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DefectHistoryResponse> listHistory(UUID projectId, UUID defectId) {
        ensureDefectExists(projectId, defectId);
        return historyRepository.findByDefectIdWithActor(defectId).stream()
                .map(h -> new DefectHistoryResponse(
                        h.getId(),
                        h.getChangedBy().getId(),
                        h.getChangedBy().getFullName(),
                        h.getFieldName(),
                        h.getOldValue(),
                        h.getNewValue(),
                        h.getReason(),
                        h.getChangedAt()
                ))
                .toList();
    }

    private void recordHistory(
            Defect defect,
            User actor,
            String field,
            String oldValue,
            String newValue,
            String reason
    ) {
        historyRepository.save(new DefectHistory(defect, actor, field, oldValue, newValue, reason));
    }

    private Defect findDetail(UUID projectId, UUID defectId) {
        return defectRepository.findDetailByIdAndProjectId(defectId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Defect not found: " + defectId));
    }

    private void ensureDefectExists(UUID projectId, UUID defectId) {
        defectRepository.findByIdAndProjectId(defectId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Defect not found: " + defectId));
    }

    private ProjectModule resolveModule(UUID projectId, UUID moduleId) {
        if (moduleId == null) {
            return null;
        }
        return moduleRepository.findByIdAndProjectId(moduleId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project module not found: " + moduleId));
    }

    private User resolveUser(UUID userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private DefectResponse toResponse(Defect d) {
        return new DefectResponse(
                d.getId(),
                d.getProject().getId(),
                d.getModule() == null ? null : d.getModule().getId(),
                d.getModule() == null ? null : d.getModule().getName(),
                d.getDefectKey(),
                d.getTitle(),
                d.getDescription(),
                d.getSeverity(),
                d.getPriority(),
                d.getStatus(),
                d.getStatus().allowedNextStates(),
                d.getSourceExecution() == null ? null : d.getSourceExecution().getId(),
                d.getTestCase() == null ? null : d.getTestCase().getId(),
                d.getTestCase() == null ? null : d.getTestCase().getCaseKey(),
                d.getReporter().getId(),
                d.getReporter().getFullName(),
                d.getAssignee() == null ? null : d.getAssignee().getId(),
                d.getAssignee() == null ? null : d.getAssignee().getFullName(),
                d.getReopenCount(),
                d.getResolvedAt(),
                d.getClosedAt(),
                d.getCreatedAt(),
                d.getUpdatedAt(),
                d.getVersion()
        );
    }

    private String trimNullable(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
