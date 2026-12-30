package com.testpilot.testsuite.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.project.entity.Project;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.repository.TestCaseRepository;
import com.testpilot.testsuite.dto.TestSuiteDtos.CreateTestSuiteRequest;
import com.testpilot.testsuite.dto.TestSuiteDtos.SuiteCaseItemResponse;
import com.testpilot.testsuite.dto.TestSuiteDtos.TestSuiteDetailResponse;
import com.testpilot.testsuite.dto.TestSuiteDtos.TestSuiteSummaryResponse;
import com.testpilot.testsuite.dto.TestSuiteDtos.UpdateTestSuiteRequest;
import com.testpilot.testsuite.entity.TestSuite;
import com.testpilot.testsuite.entity.TestSuiteCase;
import com.testpilot.testsuite.entity.TestSuiteStatus;
import com.testpilot.testsuite.repository.TestSuiteCaseRepository;
import com.testpilot.testsuite.repository.TestSuiteRepository;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.UserRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TestSuiteService {

    private final TestSuiteRepository testSuiteRepository;
    private final TestSuiteCaseRepository testSuiteCaseRepository;
    private final TestCaseRepository testCaseRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public TestSuiteService(
            TestSuiteRepository testSuiteRepository,
            TestSuiteCaseRepository testSuiteCaseRepository,
            TestCaseRepository testCaseRepository,
            UserRepository userRepository,
            ProjectService projectService,
            AuditService auditService
    ) {
        this.testSuiteRepository = testSuiteRepository;
        this.testSuiteCaseRepository = testSuiteCaseRepository;
        this.testCaseRepository = testCaseRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public TestSuiteDetailResponse createSuite(UUID projectId, CreateTestSuiteRequest request, UserPrincipal actor) {
        Project project = projectService.getActiveProjectOrThrow(projectId);
        User assignee = resolveAssignee(request.assigneeId());

        TestSuite saved = testSuiteRepository.save(new TestSuite(
                project,
                request.name().trim(),
                trimNullable(request.description()),
                assignee,
                actor.getId()
        ));

        auditService.record(
                projectId,
                actor.getId(),
                "TEST_SUITE_CREATED",
                "TEST_SUITE",
                saved.getId().toString(),
                Map.of("name", saved.getName())
        );
        return toDetailResponse(saved, List.of());
    }

    @Transactional(readOnly = true)
    public PageResponse<TestSuiteSummaryResponse> listSuites(
            UUID projectId,
            TestSuiteStatus status,
            String search,
            Pageable pageable
    ) {
        projectService.ensureProjectExists(projectId);
        Page<TestSuite> page = testSuiteRepository.searchSuites(
                projectId, status, search == null ? null : search.trim(), pageable
        );
        return PageResponse.from(page.map(suite -> new TestSuiteSummaryResponse(
                suite.getId(),
                suite.getProject().getId(),
                suite.getName(),
                suite.getDescription(),
                suite.getAssignee() == null ? null : suite.getAssignee().getId(),
                suite.getAssignee() == null ? null : suite.getAssignee().getFullName(),
                suite.getStatus(),
                testSuiteCaseRepository.countBySuiteId(suite.getId()),
                suite.getUpdatedAt(),
                suite.getVersion()
        )));
    }

    @Transactional(readOnly = true)
    public TestSuiteDetailResponse getSuite(UUID projectId, UUID suiteId) {
        TestSuite suite = findSuiteDetail(projectId, suiteId);
        List<TestSuiteCase> items = testSuiteCaseRepository.findAllBySuiteIdWithTestCase(suiteId);
        return toDetailResponse(suite, items);
    }

    @Transactional
    public TestSuiteDetailResponse updateSuite(
            UUID projectId,
            UUID suiteId,
            UpdateTestSuiteRequest request,
            UserPrincipal actor
    ) {
        projectService.getActiveProjectOrThrow(projectId);
        TestSuite suite = findSuiteDetail(projectId, suiteId);
        if (suite.isArchived()) {
            throw new BusinessRuleException("Archived test suites cannot be updated");
        }
        if (request.version() != null && !Objects.equals(suite.getVersion(), request.version())) {
            throw new ConflictException(
                    ErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    "Test suite was modified concurrently; reload and retry"
            );
        }

        suite.setName(request.name().trim());
        suite.setDescription(trimNullable(request.description()));
        suite.setAssignee(resolveAssignee(request.assigneeId()));
        TestSuite saved = testSuiteRepository.saveAndFlush(suite);

        auditService.record(
                projectId,
                actor.getId(),
                "TEST_SUITE_UPDATED",
                "TEST_SUITE",
                saved.getId().toString(),
                Map.of("name", saved.getName())
        );
        return toDetailResponse(saved, testSuiteCaseRepository.findAllBySuiteIdWithTestCase(suiteId));
    }

    @Transactional
    public TestSuiteDetailResponse archiveSuite(UUID projectId, UUID suiteId, UserPrincipal actor) {
        TestSuite suite = findSuiteDetail(projectId, suiteId);
        if (suite.isArchived()) {
            throw new BusinessRuleException("Test suite is already archived");
        }
        suite.archive(actor.getId(), Instant.now());
        TestSuite saved = testSuiteRepository.save(suite);

        auditService.record(
                projectId,
                actor.getId(),
                "TEST_SUITE_ARCHIVED",
                "TEST_SUITE",
                saved.getId().toString(),
                Map.of("name", saved.getName())
        );
        return toDetailResponse(saved, testSuiteCaseRepository.findAllBySuiteIdWithTestCase(suiteId));
    }

    @Transactional
    public TestSuiteDetailResponse addTestCase(
            UUID projectId,
            UUID suiteId,
            UUID testCaseId,
            UserPrincipal actor
    ) {
        projectService.getActiveProjectOrThrow(projectId);
        TestSuite suite = findSuiteDetail(projectId, suiteId);
        if (suite.isArchived()) {
            throw new BusinessRuleException("Cannot modify an archived test suite");
        }
        TestCase testCase = testCaseRepository.findByIdAndProjectId(testCaseId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case not found in project: " + testCaseId));
        if (testCase.isArchived()) {
            throw new BusinessRuleException("Cannot add an archived test case to a suite");
        }
        if (testSuiteCaseRepository.existsBySuiteIdAndTestCaseId(suiteId, testCaseId)) {
            throw new ConflictException("Test case is already in this suite");
        }

        int nextOrder = testSuiteCaseRepository.findMaxDisplayOrder(suiteId) + 1;
        testSuiteCaseRepository.save(new TestSuiteCase(suite, testCase, nextOrder, actor.getId()));
        return toDetailResponse(suite, testSuiteCaseRepository.findAllBySuiteIdWithTestCase(suiteId));
    }

    @Transactional
    public TestSuiteDetailResponse removeTestCase(UUID projectId, UUID suiteId, UUID testCaseId) {
        projectService.getActiveProjectOrThrow(projectId);
        TestSuite suite = findSuiteDetail(projectId, suiteId);
        TestSuiteCase entry = testSuiteCaseRepository.findBySuiteIdAndTestCaseId(suiteId, testCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case is not in this suite"));
        testSuiteCaseRepository.delete(entry);
        testSuiteCaseRepository.flush();

        // Compact remaining displayOrder values sequentially.
        List<TestSuiteCase> remaining = testSuiteCaseRepository.findAllBySuiteIdWithTestCase(suiteId);
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).setDisplayOrder(i);
        }
        testSuiteCaseRepository.saveAll(remaining);
        return toDetailResponse(suite, remaining);
    }

    @Transactional
    public TestSuiteDetailResponse reorderTestCases(
            UUID projectId,
            UUID suiteId,
            List<UUID> orderedTestCaseIds
    ) {
        projectService.getActiveProjectOrThrow(projectId);
        TestSuite suite = findSuiteDetail(projectId, suiteId);
        List<TestSuiteCase> existing = testSuiteCaseRepository.findAllBySuiteIdWithTestCase(suiteId);

        Map<UUID, TestSuiteCase> byCaseId = existing.stream()
                .collect(Collectors.toMap(sc -> sc.getTestCase().getId(), Function.identity()));
        Set<UUID> requestedSet = new HashSet<>(orderedTestCaseIds);

        if (orderedTestCaseIds.size() != requestedSet.size()) {
            throw new BusinessRuleException("Duplicate test case IDs provided in reorder list");
        }
        if (!requestedSet.equals(byCaseId.keySet())) {
            throw new BusinessRuleException("Reorder list must contain exactly the test cases currently in the suite");
        }

        for (int i = 0; i < orderedTestCaseIds.size(); i++) {
            byCaseId.get(orderedTestCaseIds.get(i)).setDisplayOrder(i);
        }
        testSuiteCaseRepository.saveAll(existing);
        return toDetailResponse(suite, testSuiteCaseRepository.findAllBySuiteIdWithTestCase(suiteId));
    }

    private TestSuite findSuiteDetail(UUID projectId, UUID suiteId) {
        return testSuiteRepository.findDetailByIdAndProjectId(suiteId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Test suite not found: " + suiteId));
    }

    private User resolveAssignee(UUID assigneeId) {
        if (assigneeId == null) {
            return null;
        }
        return userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found: " + assigneeId));
    }

    private TestSuiteDetailResponse toDetailResponse(TestSuite suite, List<TestSuiteCase> items) {
        List<SuiteCaseItemResponse> caseResponses = items.stream()
                .map(sc -> new SuiteCaseItemResponse(
                        sc.getTestCase().getId(),
                        sc.getTestCase().getCaseKey(),
                        sc.getTestCase().getTitle(),
                        sc.getTestCase().getModule() == null ? null : sc.getTestCase().getModule().getName(),
                        sc.getTestCase().getPriority(),
                        sc.getTestCase().getTestType(),
                        sc.getTestCase().getStatus(),
                        sc.getDisplayOrder()
                ))
                .toList();
        return new TestSuiteDetailResponse(
                suite.getId(),
                suite.getProject().getId(),
                suite.getName(),
                suite.getDescription(),
                suite.getAssignee() == null ? null : suite.getAssignee().getId(),
                suite.getAssignee() == null ? null : suite.getAssignee().getFullName(),
                suite.getStatus(),
                caseResponses,
                suite.getCreatedAt(),
                suite.getUpdatedAt(),
                suite.getVersion()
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
