package com.testpilot.automation.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.automation.dto.AutomationDtos.AutomationClientCreatedResponse;
import com.testpilot.automation.dto.AutomationDtos.AutomationClientResponse;
import com.testpilot.automation.dto.AutomationDtos.AutomationRunResponse;
import com.testpilot.automation.dto.AutomationDtos.AutomationTestResultItem;
import com.testpilot.automation.dto.AutomationDtos.CreateAutomationClientRequest;
import com.testpilot.automation.dto.AutomationDtos.IngestAutomationRunRequest;
import com.testpilot.automation.dto.AutomationDtos.RejectedResultDetail;
import com.testpilot.automation.entity.AutomationClient;
import com.testpilot.automation.entity.AutomationRun;
import com.testpilot.automation.repository.AutomationClientRepository;
import com.testpilot.automation.repository.AutomationRunRepository;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ForbiddenOperationException;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.common.exception.UnauthorizedException;
import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.entity.TestCycle;
import com.testpilot.execution.entity.TestCycleStatus;
import com.testpilot.execution.entity.TestExecution;
import com.testpilot.execution.repository.TestCycleRepository;
import com.testpilot.execution.repository.TestExecutionRepository;
import com.testpilot.project.entity.Project;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.TokenHasher;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.entity.TestCaseVersion;
import com.testpilot.testcase.repository.TestCaseRepository;
import com.testpilot.testcase.repository.TestCaseVersionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AutomationService {

    private final AutomationClientRepository clientRepository;
    private final AutomationRunRepository runRepository;
    private final TestCycleRepository cycleRepository;
    private final TestCaseRepository testCaseRepository;
    private final TestCaseVersionRepository versionRepository;
    private final TestExecutionRepository executionRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public AutomationService(
            AutomationClientRepository clientRepository,
            AutomationRunRepository runRepository,
            TestCycleRepository cycleRepository,
            TestCaseRepository testCaseRepository,
            TestCaseVersionRepository versionRepository,
            TestExecutionRepository executionRepository,
            ProjectService projectService,
            AuditService auditService
    ) {
        this.clientRepository = clientRepository;
        this.runRepository = runRepository;
        this.cycleRepository = cycleRepository;
        this.testCaseRepository = testCaseRepository;
        this.versionRepository = versionRepository;
        this.executionRepository = executionRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public AutomationClientCreatedResponse createClient(
            UUID projectId,
            CreateAutomationClientRequest request,
            UserPrincipal actor
    ) {
        Project project = projectService.getActiveProjectOrThrow(projectId);
        String rawApiKey = "tp_" + TokenHasher.generateOpaqueToken();
        String prefix = rawApiKey.substring(0, 12);
        String hash = TokenHasher.sha256Hex(rawApiKey);

        AutomationClient saved = clientRepository.save(new AutomationClient(
                project,
                request.name().trim(),
                prefix,
                hash,
                request.expiresAt(),
                actor.getId()
        ));

        auditService.record(
                projectId,
                actor.getId(),
                "AUTOMATION_CLIENT_CREATED",
                "AUTOMATION_CLIENT",
                saved.getId().toString(),
                Map.of("name", saved.getName(), "prefix", prefix)
        );
        return new AutomationClientCreatedResponse(toClientResponse(saved), rawApiKey);
    }

    @Transactional(readOnly = true)
    public List<AutomationClientResponse> listClients(UUID projectId) {
        projectService.ensureProjectExists(projectId);
        return clientRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(this::toClientResponse)
                .toList();
    }

    @Transactional
    public AutomationClientResponse setClientEnabled(
            UUID projectId,
            UUID clientId,
            boolean enabled,
            UserPrincipal actor
    ) {
        AutomationClient client = clientRepository.findByIdAndProjectId(clientId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Automation client not found: " + clientId));
        client.setEnabled(enabled);
        AutomationClient saved = clientRepository.save(client);
        auditService.record(
                projectId,
                actor.getId(),
                enabled ? "AUTOMATION_CLIENT_ENABLED" : "AUTOMATION_CLIENT_DISABLED",
                "AUTOMATION_CLIENT",
                saved.getId().toString(),
                Map.of("enabled", enabled)
        );
        return toClientResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AutomationRunResponse> listRuns(UUID projectId) {
        projectService.ensureProjectExists(projectId);
        return runRepository.findTop20ByProjectIdOrderByReceivedAtDesc(projectId).stream()
                .map(r -> toRunResponse(r, r.getTotalCount(), List.of()))
                .toList();
    }

    /**
     * Ingests Playwright (or compatible) automated execution results using {@code X-API-Key} authentication.
     * Prevents duplicate submissions via UNIQUE(automation_client_id, external_run_id).
     */
    @Transactional
    public AutomationRunResponse ingestRun(String rawApiKey, IngestAutomationRunRequest request) {
        if (rawApiKey == null || rawApiKey.isBlank()) {
            throw new UnauthorizedException(ErrorCode.UNAUTHORIZED, "Missing X-API-Key header");
        }

        Instant now = Instant.now();
        String keyHash = TokenHasher.sha256Hex(rawApiKey.trim());
        AutomationClient client = clientRepository.findByApiKeyHash(keyHash)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Invalid automation API key"));
        if (!client.isEnabled()) {
            throw new UnauthorizedException(ErrorCode.ACCOUNT_DISABLED, "Automation client is disabled");
        }
        if (client.isExpired(now)) {
            throw new UnauthorizedException(ErrorCode.TOKEN_EXPIRED, "Automation API key has expired");
        }

        Project project = client.getProject();
        if (!project.getProjectKey().equalsIgnoreCase(request.projectKey().trim())) {
            throw new ForbiddenOperationException(
                    "API key is scoped to project '" + project.getProjectKey()
                            + "' and cannot submit results for '" + request.projectKey() + "'"
            );
        }
        if (project.isArchived()) {
            throw new BusinessRuleException("Cannot submit automation results to an archived project");
        }

        String externalRunId = request.externalRunId().trim();
        if (runRepository.existsByAutomationClientIdAndExternalRunId(client.getId(), externalRunId)) {
            throw new ConflictException(
                    "Duplicate automation submission: externalRunId '" + externalRunId + "' was already ingested"
            );
        }

        TestCycle cycle = resolveOrCreateCycle(project, request);

        List<RejectedResultDetail> rejected = new ArrayList<>();
        List<TestExecution> toPersist = new ArrayList<>();
        Map<UUID, Integer> nextAttemptByCase = new java.util.HashMap<>();
        int passed = 0;
        int failed = 0;
        int skipped = 0;
        long totalDuration = 0;

        for (int i = 0; i < request.results().size(); i++) {
            AutomationTestResultItem item = request.results().get(i);
            String ref = item.caseKey() != null ? item.caseKey() : String.valueOf(item.testCaseId());
            Optional<TestCase> testCaseOpt = resolveTestCase(project.getId(), item);
            if (testCaseOpt.isEmpty()) {
                rejected.add(new RejectedResultDetail(i, ref, "Test case not found in project " + project.getProjectKey()));
                continue;
            }
            TestCase tc = testCaseOpt.get();
            if (tc.isArchived()) {
                rejected.add(new RejectedResultDetail(i, ref, "Test case is archived and cannot accept executions"));
                continue;
            }
            TestCaseVersion version = versionRepository
                    .findByTestCaseIdAndVersionNumber(tc.getId(), tc.getCurrentVersion())
                    .orElse(null);
            if (version == null) {
                rejected.add(new RejectedResultDetail(i, ref, "Missing version snapshot for test case"));
                continue;
            }

            if (item.status() == ExecutionStatus.PASS) {
                passed++;
            } else if (item.status() == ExecutionStatus.FAIL) {
                failed++;
            } else if (item.status() == ExecutionStatus.SKIPPED) {
                skipped++;
            }
            if (item.durationMs() != null) {
                totalDuration += item.durationMs();
            }

            int nextAttempt = nextAttemptByCase.computeIfAbsent(
                    tc.getId(),
                    id -> executionRepository.findMaxAttemptNumber(cycle.getId(), id)
            ) + 1;
            nextAttemptByCase.put(tc.getId(), nextAttempt);
            toPersist.add(new TestExecution(
                    project,
                    cycle,
                    tc,
                    version,
                    null,
                    null,
                    nextAttempt,
                    item.status(),
                    item.actualResult(),
                    item.comments(),
                    item.durationMs(),
                    null
            ));
        }

        if (toPersist.isEmpty()) {
            throw new BusinessRuleException(
                    "No valid test execution results could be ingested. Rejected: " + rejected.size()
            );
        }

        AutomationRun run = runRepository.saveAndFlush(new AutomationRun(
                project,
                client,
                cycle,
                externalRunId,
                request.sourceFramework() == null || request.sourceFramework().isBlank()
                        ? "PLAYWRIGHT" : request.sourceFramework().trim().toUpperCase(),
                request.branch(),
                request.commitSha(),
                request.environment(),
                request.runnerMetadata(),
                request.results().size(),
                passed,
                failed,
                skipped,
                totalDuration
        ));

        for (TestExecution exec : toPersist) {
            executionRepository.save(new TestExecution(
                    exec.getProject(),
                    exec.getCycle(),
                    exec.getTestCase(),
                    exec.getTestCaseVersionRef(),
                    null,
                    run.getId(),
                    exec.getAttemptNumber(),
                    exec.getStatus(),
                    exec.getActualResult(),
                    exec.getComments(),
                    exec.getDurationMs(),
                    null
            ));
        }

        client.setLastUsedAt(now);
        clientRepository.save(client);

        return toRunResponse(run, toPersist.size(), rejected);
    }

    private TestCycle resolveOrCreateCycle(Project project, IngestAutomationRunRequest request) {
        if (request.cycleId() != null) {
            TestCycle cycle = cycleRepository.findByIdAndProjectId(request.cycleId(), project.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Cycle not found in project: " + request.cycleId()));
            if (cycle.getStatus() == TestCycleStatus.COMPLETED || cycle.getStatus() == TestCycleStatus.ABORTED) {
                throw new BusinessRuleException("Target cycle is " + cycle.getStatus() + " and cannot accept results");
            }
            return cycle;
        }
        TestCycle autoCycle = new TestCycle(
                project,
                "Playwright Run " + request.externalRunId().trim(),
                "Auto-created from automation submission",
                request.environment(),
                java.time.LocalDate.now(),
                java.time.LocalDate.now(),
                null
        );
        autoCycle.setStatus(TestCycleStatus.IN_PROGRESS);
        return cycleRepository.saveAndFlush(autoCycle);
    }

    private Optional<TestCase> resolveTestCase(UUID projectId, AutomationTestResultItem item) {
        if (item.testCaseId() != null) {
            return testCaseRepository.findByIdAndProjectId(item.testCaseId(), projectId);
        }
        if (item.caseKey() != null && !item.caseKey().isBlank()) {
            return testCaseRepository.findByProjectIdAndCaseKeyIgnoreCase(projectId, item.caseKey().trim());
        }
        return Optional.empty();
    }

    private AutomationClientResponse toClientResponse(AutomationClient c) {
        return new AutomationClientResponse(
                c.getId(),
                c.getProject().getId(),
                c.getName(),
                c.getApiKeyPrefix(),
                c.isEnabled(),
                c.getLastUsedAt(),
                c.getExpiresAt(),
                c.getCreatedAt()
        );
    }

    private AutomationRunResponse toRunResponse(
            AutomationRun r,
            int acceptedCount,
            List<RejectedResultDetail> rejected
    ) {
        return new AutomationRunResponse(
                r.getId(),
                r.getProject().getId(),
                r.getCycle() == null ? null : r.getCycle().getId(),
                r.getExternalRunId(),
                r.getSourceFramework(),
                r.getBranch(),
                r.getCommitSha(),
                r.getEnvironment(),
                r.getTotalCount(),
                r.getPassedCount(),
                r.getFailedCount(),
                r.getSkippedCount(),
                r.getDurationMs(),
                acceptedCount,
                rejected,
                r.getReceivedAt()
        );
    }
}
