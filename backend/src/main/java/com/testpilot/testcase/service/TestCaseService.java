package com.testpilot.testcase.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.project.entity.Project;
import com.testpilot.project.entity.ProjectModule;
import com.testpilot.project.repository.ProjectModuleRepository;
import com.testpilot.project.repository.ProjectRepository;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.dto.TestCaseDtos.CreateTestCaseRequest;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseDetailResponse;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseSummaryResponse;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseVersionResponse;
import com.testpilot.testcase.dto.TestCaseDtos.TestStepRequest;
import com.testpilot.testcase.dto.TestCaseDtos.TestStepResponse;
import com.testpilot.testcase.dto.TestCaseDtos.UpdateTestCaseRequest;
import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestCaseVersion;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestStep;
import com.testpilot.testcase.entity.TestType;
import com.testpilot.testcase.repository.TestCaseRepository;
import com.testpilot.testcase.repository.TestCaseVersionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
public class TestCaseService {

    private final TestCaseRepository testCaseRepository;
    private final TestCaseVersionRepository testCaseVersionRepository;
    private final ProjectRepository projectRepository;
    private final ProjectModuleRepository projectModuleRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public TestCaseService(
            TestCaseRepository testCaseRepository,
            TestCaseVersionRepository testCaseVersionRepository,
            ProjectRepository projectRepository,
            ProjectModuleRepository projectModuleRepository,
            ProjectService projectService,
            AuditService auditService
    ) {
        this.testCaseRepository = testCaseRepository;
        this.testCaseVersionRepository = testCaseVersionRepository;
        this.projectRepository = projectRepository;
        this.projectModuleRepository = projectModuleRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public TestCaseDetailResponse createTestCase(
            UUID projectId,
            CreateTestCaseRequest request,
            UserPrincipal actor
    ) {
        Project project = projectService.getActiveProjectOrThrow(projectId);
        ProjectModule module = resolveModule(projectId, request.moduleId());

        TestCaseStatus initialStatus = request.status() == null ? TestCaseStatus.ACTIVE : request.status();
        if (initialStatus == TestCaseStatus.ARCHIVED) {
            throw new BusinessRuleException("Cannot create a test case directly in ARCHIVED status");
        }

        int seq = projectRepository.allocateNextCaseNumber(projectId);
        String caseKey = String.format("%s-TC-%03d", project.getProjectKey(), seq);

        TestCase testCase = new TestCase(
                project,
                module,
                caseKey,
                request.title().trim(),
                trimNullable(request.description()),
                trimNullable(request.preconditions()),
                request.priority() == null ? TestPriority.MEDIUM : request.priority(),
                request.testType() == null ? TestType.FUNCTIONAL : request.testType(),
                initialStatus,
                actor.getId()
        );
        appendSteps(testCase, request.steps());

        TestCase saved = testCaseRepository.saveAndFlush(testCase);
        saveVersionSnapshot(saved, "Initial version", actor.getId());

        auditService.record(
                projectId,
                actor.getId(),
                "TEST_CASE_CREATED",
                "TEST_CASE",
                saved.getId().toString(),
                Map.of("caseKey", saved.getCaseKey(), "title", saved.getTitle())
        );

        return toDetailResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<TestCaseSummaryResponse> listTestCases(
            UUID projectId,
            TestCaseStatus status,
            TestPriority priority,
            TestType testType,
            UUID moduleId,
            String search,
            Pageable pageable
    ) {
        projectService.ensureProjectExists(projectId);
        Page<UUID> idPage = testCaseRepository.findIdsByFilter(
                projectId,
                status,
                priority,
                testType,
                moduleId,
                search == null ? null : search.trim(),
                pageable
        );
        if (idPage.isEmpty()) {
            return PageResponse.from(Page.empty(pageable));
        }

        Map<UUID, TestCase> byId = testCaseRepository.findAllWithModuleByIdIn(idPage.getContent()).stream()
                .collect(Collectors.toMap(TestCase::getId, Function.identity()));
        List<TestCaseSummaryResponse> ordered = idPage.getContent().stream()
                .map(byId::get)
                .map(this::toSummaryResponse)
                .toList();

        return PageResponse.from(new PageImpl<>(ordered, pageable, idPage.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public TestCaseDetailResponse getTestCase(UUID projectId, UUID testCaseId) {
        TestCase testCase = testCaseRepository.findDetailByIdAndProjectId(testCaseId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found: " + testCaseId));
        return toDetailResponse(testCase);
    }

    @Transactional
    public TestCaseDetailResponse updateTestCase(
            UUID projectId,
            UUID testCaseId,
            UpdateTestCaseRequest request,
            UserPrincipal actor
    ) {
        projectService.getActiveProjectOrThrow(projectId);
        TestCase testCase = testCaseRepository.findDetailByIdAndProjectId(testCaseId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found: " + testCaseId));
        if (testCase.isArchived()) {
            throw new BusinessRuleException("Archived test cases cannot be updated");
        }
        if (request.version() != null && !Objects.equals(testCase.getVersion(), request.version())) {
            throw new ConflictException(
                    ErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    "Test case was modified concurrently; reload and retry"
            );
        }
        if (request.status() == TestCaseStatus.ARCHIVED) {
            throw new BusinessRuleException("Use the archive endpoint to archive a test case");
        }

        testCase.setModule(resolveModule(projectId, request.moduleId()));
        testCase.setTitle(request.title().trim());
        testCase.setDescription(trimNullable(request.description()));
        testCase.setPreconditions(trimNullable(request.preconditions()));
        if (request.priority() != null) {
            testCase.setPriority(request.priority());
        }
        if (request.testType() != null) {
            testCase.setTestType(request.testType());
        }
        if (request.status() != null) {
            testCase.setStatus(request.status());
        }
        testCase.setUpdatedBy(actor.getId());
        testCase.incrementVersion();

        // Flush deletions before re-inserting step numbers to avoid UNIQUE(test_case_id, step_number) collisions.
        if (request.steps() != null) {
            testCase.clearSteps();
            testCaseRepository.saveAndFlush(testCase);
            appendSteps(testCase, request.steps());
        }

        TestCase saved = testCaseRepository.saveAndFlush(testCase);
        String summary = trimNullable(request.changeSummary());
        saveVersionSnapshot(saved, summary == null ? "Updated test case" : summary, actor.getId());

        auditService.record(
                projectId,
                actor.getId(),
                "TEST_CASE_UPDATED",
                "TEST_CASE",
                saved.getId().toString(),
                Map.of("caseKey", saved.getCaseKey(), "versionNumber", saved.getCurrentVersion())
        );

        return toDetailResponse(saved);
    }

    @Transactional
    public TestCaseDetailResponse duplicateTestCase(UUID projectId, UUID testCaseId, UserPrincipal actor) {
        Project project = projectService.getActiveProjectOrThrow(projectId);
        TestCase source = testCaseRepository.findDetailByIdAndProjectId(testCaseId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found: " + testCaseId));

        int seq = projectRepository.allocateNextCaseNumber(projectId);
        String caseKey = String.format("%s-TC-%03d", project.getProjectKey(), seq);

        TestCase copy = new TestCase(
                project,
                source.getModule(),
                caseKey,
                source.getTitle() + " (Copy)",
                source.getDescription(),
                source.getPreconditions(),
                source.getPriority(),
                source.getTestType(),
                TestCaseStatus.DRAFT,
                actor.getId()
        );
        int number = 1;
        for (TestStep step : source.getSteps()) {
            copy.addStep(number++, step.getAction(), step.getTestData(), step.getExpectedResult());
        }

        TestCase saved = testCaseRepository.saveAndFlush(copy);
        saveVersionSnapshot(saved, "Duplicated from " + source.getCaseKey(), actor.getId());

        auditService.record(
                projectId,
                actor.getId(),
                "TEST_CASE_DUPLICATED",
                "TEST_CASE",
                saved.getId().toString(),
                Map.of("sourceCaseKey", source.getCaseKey(), "newCaseKey", saved.getCaseKey())
        );
        return toDetailResponse(saved);
    }

    @Transactional
    public TestCaseDetailResponse archiveTestCase(UUID projectId, UUID testCaseId, UserPrincipal actor) {
        TestCase testCase = testCaseRepository.findDetailByIdAndProjectId(testCaseId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found: " + testCaseId));
        if (testCase.isArchived()) {
            throw new BusinessRuleException("Test case is already archived");
        }
        testCase.archive(actor.getId(), Instant.now());
        TestCase saved = testCaseRepository.save(testCase);

        auditService.record(
                projectId,
                actor.getId(),
                "TEST_CASE_ARCHIVED",
                "TEST_CASE",
                saved.getId().toString(),
                Map.of("caseKey", saved.getCaseKey())
        );
        return toDetailResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TestCaseVersionResponse> getVersionHistory(UUID projectId, UUID testCaseId) {
        testCaseRepository.findByIdAndProjectId(testCaseId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found: " + testCaseId));
        return testCaseVersionRepository.findByTestCaseIdOrderByVersionNumberDesc(testCaseId).stream()
                .map(v -> new TestCaseVersionResponse(
                        v.getId(),
                        v.getVersionNumber(),
                        v.getSnapshotJson(),
                        v.getChangeSummary(),
                        v.getCreatedBy(),
                        v.getCreatedAt()
                ))
                .toList();
    }

    private ProjectModule resolveModule(UUID projectId, UUID moduleId) {
        if (moduleId == null) {
            return null;
        }
        return projectModuleRepository.findByIdAndProjectId(moduleId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project module not found: " + moduleId));
    }

    private void appendSteps(TestCase testCase, List<TestStepRequest> stepRequests) {
        if (stepRequests == null) {
            return;
        }
        int stepNum = 1;
        for (TestStepRequest step : stepRequests) {
            testCase.addStep(stepNum++, step.action().trim(), trimNullable(step.testData()), step.expectedResult().trim());
        }
    }

    private void saveVersionSnapshot(TestCase tc, String changeSummary, UUID actorId) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("caseKey", tc.getCaseKey());
        snapshot.put("title", tc.getTitle());
        snapshot.put("description", tc.getDescription());
        snapshot.put("preconditions", tc.getPreconditions());
        snapshot.put("priority", tc.getPriority().name());
        snapshot.put("testType", tc.getTestType().name());
        snapshot.put("status", tc.getStatus().name());
        snapshot.put("moduleId", tc.getModule() == null ? null : tc.getModule().getId().toString());
        snapshot.put("moduleName", tc.getModule() == null ? null : tc.getModule().getName());

        List<Map<String, Object>> stepSnapshots = new ArrayList<>();
        for (TestStep step : tc.getSteps()) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("stepNumber", step.getStepNumber());
            s.put("action", step.getAction());
            s.put("testData", step.getTestData());
            s.put("expectedResult", step.getExpectedResult());
            stepSnapshots.add(s);
        }
        snapshot.put("steps", stepSnapshots);

        testCaseVersionRepository.save(new TestCaseVersion(
                tc,
                tc.getCurrentVersion(),
                snapshot,
                changeSummary,
                actorId
        ));
    }

    private TestCaseSummaryResponse toSummaryResponse(TestCase tc) {
        return new TestCaseSummaryResponse(
                tc.getId(),
                tc.getProject().getId(),
                tc.getModule() == null ? null : tc.getModule().getId(),
                tc.getModule() == null ? null : tc.getModule().getName(),
                tc.getCaseKey(),
                tc.getTitle(),
                tc.getPriority(),
                tc.getTestType(),
                tc.getStatus(),
                tc.getCurrentVersion(),
                tc.getUpdatedAt(),
                tc.getVersion()
        );
    }

    private TestCaseDetailResponse toDetailResponse(TestCase tc) {
        List<TestStepResponse> stepResponses = tc.getSteps().stream()
                .map(s -> new TestStepResponse(
                        s.getId(), s.getStepNumber(), s.getAction(), s.getTestData(), s.getExpectedResult()
                ))
                .toList();
        return new TestCaseDetailResponse(
                tc.getId(),
                tc.getProject().getId(),
                tc.getModule() == null ? null : tc.getModule().getId(),
                tc.getModule() == null ? null : tc.getModule().getName(),
                tc.getCaseKey(),
                tc.getTitle(),
                tc.getDescription(),
                tc.getPreconditions(),
                tc.getPriority(),
                tc.getTestType(),
                tc.getStatus(),
                tc.getCurrentVersion(),
                stepResponses,
                tc.getCreatedBy(),
                tc.getUpdatedBy(),
                tc.getArchivedAt(),
                tc.getCreatedAt(),
                tc.getUpdatedAt(),
                tc.getVersion()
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
