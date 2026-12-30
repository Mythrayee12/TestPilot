package com.testpilot.execution.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.execution.dto.ExecutionDtos.CreateTestCycleRequest;
import com.testpilot.execution.dto.ExecutionDtos.CycleSuiteRef;
import com.testpilot.execution.dto.ExecutionDtos.RecordExecutionRequest;
import com.testpilot.execution.dto.ExecutionDtos.TestCycleResponse;
import com.testpilot.execution.dto.ExecutionDtos.TestExecutionResponse;
import com.testpilot.execution.dto.ExecutionDtos.UpdateTestCycleRequest;
import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.entity.TestCycle;
import com.testpilot.execution.entity.TestCycleStatus;
import com.testpilot.execution.entity.TestExecution;
import com.testpilot.execution.repository.TestCycleRepository;
import com.testpilot.execution.repository.TestExecutionRepository;
import com.testpilot.project.entity.Project;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.entity.TestCaseVersion;
import com.testpilot.testcase.repository.TestCaseRepository;
import com.testpilot.testcase.repository.TestCaseVersionRepository;
import com.testpilot.testsuite.entity.TestSuite;
import com.testpilot.testsuite.repository.TestSuiteRepository;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.UserRepository;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExecutionService {

    private final TestCycleRepository testCycleRepository;
    private final TestExecutionRepository testExecutionRepository;
    private final TestSuiteRepository testSuiteRepository;
    private final TestCaseRepository testCaseRepository;
    private final TestCaseVersionRepository testCaseVersionRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public ExecutionService(
            TestCycleRepository testCycleRepository,
            TestExecutionRepository testExecutionRepository,
            TestSuiteRepository testSuiteRepository,
            TestCaseRepository testCaseRepository,
            TestCaseVersionRepository testCaseVersionRepository,
            UserRepository userRepository,
            ProjectService projectService,
            AuditService auditService
    ) {
        this.testCycleRepository = testCycleRepository;
        this.testExecutionRepository = testExecutionRepository;
        this.testSuiteRepository = testSuiteRepository;
        this.testCaseRepository = testCaseRepository;
        this.testCaseVersionRepository = testCaseVersionRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public TestCycleResponse createCycle(UUID projectId, CreateTestCycleRequest request, UserPrincipal actor) {
        Project project = projectService.getActiveProjectOrThrow(projectId);
        validateDates(request.startDate(), request.endDate());

        TestCycle cycle = new TestCycle(
                project,
                request.name().trim(),
                trimNullable(request.description()),
                trimNullable(request.environment()),
                request.startDate(),
                request.endDate(),
                actor.getId()
        );
        if (request.suiteIds() != null && !request.suiteIds().isEmpty()) {
            cycle.getSuites().addAll(resolveSuites(projectId, request.suiteIds()));
        }

        TestCycle saved = testCycleRepository.saveAndFlush(cycle);
        auditService.record(
                projectId,
                actor.getId(),
                "TEST_CYCLE_CREATED",
                "TEST_CYCLE",
                saved.getId().toString(),
                Map.of("name", saved.getName())
        );
        return toCycleResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<TestCycleResponse> listCycles(
            UUID projectId,
            TestCycleStatus status,
            String search,
            Pageable pageable
    ) {
        projectService.ensureProjectExists(projectId);
        Page<TestCycle> page = testCycleRepository.searchCycles(
                projectId, status, search == null ? null : search.trim(), pageable
        );
        return PageResponse.from(page.map(this::toCycleResponse));
    }

    @Transactional(readOnly = true)
    public TestCycleResponse getCycle(UUID projectId, UUID cycleId) {
        TestCycle cycle = testCycleRepository.findDetailByIdAndProjectId(cycleId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test cycle not found: " + cycleId));
        return toCycleResponse(cycle);
    }

    @Transactional
    public TestCycleResponse updateCycle(
            UUID projectId,
            UUID cycleId,
            UpdateTestCycleRequest request,
            UserPrincipal actor
    ) {
        projectService.getActiveProjectOrThrow(projectId);
        TestCycle cycle = testCycleRepository.findDetailByIdAndProjectId(cycleId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test cycle not found: " + cycleId));
        if (request.version() != null && !Objects.equals(cycle.getVersion(), request.version())) {
            throw new ConflictException(
                    ErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    "Test cycle was modified concurrently; reload and retry"
            );
        }
        validateDates(request.startDate(), request.endDate());

        cycle.setName(request.name().trim());
        cycle.setDescription(trimNullable(request.description()));
        cycle.setEnvironment(trimNullable(request.environment()));
        if (request.status() != null) {
            cycle.setStatus(request.status());
        }
        cycle.setStartDate(request.startDate());
        cycle.setEndDate(request.endDate());
        if (request.suiteIds() != null) {
            cycle.getSuites().clear();
            cycle.getSuites().addAll(resolveSuites(projectId, request.suiteIds()));
        }

        TestCycle saved = testCycleRepository.saveAndFlush(cycle);
        auditService.record(
                projectId,
                actor.getId(),
                "TEST_CYCLE_UPDATED",
                "TEST_CYCLE",
                saved.getId().toString(),
                Map.of("name", saved.getName(), "status", saved.getStatus().name())
        );
        return toCycleResponse(saved);
    }

    @Transactional
    public TestExecutionResponse recordExecution(
            UUID projectId,
            UUID cycleId,
            RecordExecutionRequest request,
            UserPrincipal actor
    ) {
        Project project = projectService.getActiveProjectOrThrow(projectId);
        TestCycle cycle = testCycleRepository.findByIdAndProjectId(cycleId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test cycle not found: " + cycleId));
        if (cycle.getStatus() == TestCycleStatus.COMPLETED || cycle.getStatus() == TestCycleStatus.ABORTED) {
            throw new BusinessRuleException("Cannot record executions in a " + cycle.getStatus() + " cycle");
        }

        TestCase testCase = testCaseRepository.findByIdAndProjectId(request.testCaseId(), projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found in project: " + request.testCaseId()));
        if (testCase.isArchived()) {
            throw new BusinessRuleException("Archived test case '" + testCase.getCaseKey() + "' cannot be executed");
        }

        TestCaseVersion currentVersion = testCaseVersionRepository
                .findByTestCaseIdAndVersionNumber(testCase.getId(), testCase.getCurrentVersion())
                .orElseThrow(() -> new IllegalStateException("Missing version snapshot for test case " + testCase.getCaseKey()));

        TestSuite suite = null;
        if (request.suiteId() != null) {
            suite = testSuiteRepository.findDetailByIdAndProjectId(request.suiteId(), projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Test suite not found in project: " + request.suiteId()));
        }

        User executor = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        int nextAttempt = testExecutionRepository.findMaxAttemptNumber(cycleId, testCase.getId()) + 1;
        TestExecution saved = testExecutionRepository.saveAndFlush(new TestExecution(
                project,
                cycle,
                testCase,
                currentVersion,
                suite,
                null,
                nextAttempt,
                request.status(),
                trimNullable(request.actualResult()),
                trimNullable(request.comments()),
                request.durationMs(),
                executor
        ));

        if (cycle.getStatus() == TestCycleStatus.PLANNED) {
            cycle.setStatus(TestCycleStatus.IN_PROGRESS);
            testCycleRepository.save(cycle);
        }

        return toExecutionResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<TestExecutionResponse> listCycleExecutions(
            UUID projectId,
            UUID cycleId,
            ExecutionStatus status,
            UUID testCaseId,
            Pageable pageable
    ) {
        testCycleRepository.findByIdAndProjectId(cycleId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test cycle not found: " + cycleId));

        Page<UUID> idPage = testExecutionRepository.findIdsByCycle(projectId, cycleId, status, testCaseId, pageable);
        if (idPage.isEmpty()) {
            return PageResponse.from(Page.empty(pageable));
        }
        Map<UUID, TestExecution> byId = testExecutionRepository.findAllDetailsByIdIn(idPage.getContent()).stream()
                .collect(Collectors.toMap(TestExecution::getId, Function.identity()));
        List<TestExecutionResponse> ordered = idPage.getContent().stream()
                .map(byId::get)
                .map(this::toExecutionResponse)
                .toList();
        return PageResponse.from(new PageImpl<>(ordered, pageable, idPage.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public List<TestExecutionResponse> getTestCaseHistory(UUID projectId, UUID testCaseId) {
        testCaseRepository.findByIdAndProjectId(testCaseId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found: " + testCaseId));
        return testExecutionRepository.findHistoryByTestCase(projectId, testCaseId).stream()
                .map(this::toExecutionResponse)
                .toList();
    }

    private Set<TestSuite> resolveSuites(UUID projectId, List<UUID> suiteIds) {
        Set<TestSuite> suites = new HashSet<>();
        for (UUID suiteId : suiteIds) {
            TestSuite suite = testSuiteRepository.findDetailByIdAndProjectId(suiteId, projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Test suite not found in project: " + suiteId));
            suites.add(suite);
        }
        return suites;
    }

    private void validateDates(java.time.LocalDate start, java.time.LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BusinessRuleException("Cycle end date cannot be before start date");
        }
    }

    private TestCycleResponse toCycleResponse(TestCycle c) {
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (ExecutionStatus status : ExecutionStatus.values()) {
            statusCounts.put(status.name(), 0L);
        }
        for (Object[] row : testExecutionRepository.countStatusesByCycle(c.getId())) {
            ExecutionStatus st = (ExecutionStatus) row[0];
            Long count = (Long) row[1];
            statusCounts.put(st.name(), count);
        }

        List<CycleSuiteRef> suiteRefs = c.getSuites().stream()
                .sorted(Comparator.comparing(TestSuite::getName))
                .map(s -> new CycleSuiteRef(s.getId(), s.getName()))
                .toList();

        return new TestCycleResponse(
                c.getId(),
                c.getProject().getId(),
                c.getName(),
                c.getDescription(),
                c.getEnvironment(),
                c.getStatus(),
                c.getStartDate(),
                c.getEndDate(),
                suiteRefs,
                statusCounts,
                c.getCreatedAt(),
                c.getUpdatedAt(),
                c.getVersion()
        );
    }

    public TestExecutionResponse toExecutionResponse(TestExecution e) {
        return new TestExecutionResponse(
                e.getId(),
                e.getProject().getId(),
                e.getCycle().getId(),
                e.getCycle().getName(),
                e.getTestCase().getId(),
                e.getTestCase().getCaseKey(),
                e.getTestCase().getTitle(),
                e.getTestCaseVersion(),
                e.getSuite() == null ? null : e.getSuite().getId(),
                e.getSuite() == null ? null : e.getSuite().getName(),
                e.getAutomationRunId(),
                e.getAttemptNumber(),
                e.getStatus(),
                e.getActualResult(),
                e.getComments(),
                e.getDurationMs(),
                e.getExecutedBy() == null ? null : e.getExecutedBy().getId(),
                e.getExecutedBy() == null ? "Automation" : e.getExecutedBy().getFullName(),
                e.getExecutedAt()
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
