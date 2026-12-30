package com.testpilot.execution.entity;

import com.testpilot.project.entity.Project;
import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.entity.TestCaseVersion;
import com.testpilot.testsuite.entity.TestSuite;
import com.testpilot.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "test_executions")
public class TestExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cycle_id", nullable = false)
    private TestCycle cycle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_case_id", nullable = false)
    private TestCase testCase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_case_version_id", nullable = false)
    private TestCaseVersion testCaseVersionRef;

    @Column(name = "test_case_version", nullable = false)
    private int testCaseVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "suite_id")
    private TestSuite suite;

    @Column(name = "automation_run_id")
    private UUID automationRunId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ExecutionStatus status;

    @Column(name = "actual_result")
    private String actualResult;

    @Column(name = "comments")
    private String comments;

    @Column(name = "duration_ms")
    private Long durationMs;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "executed_by")
    private User executedBy;

    @Column(name = "executed_at", nullable = false, updatable = false)
    private Instant executedAt = Instant.now();

    protected TestExecution() {
    }

    public TestExecution(
            Project project,
            TestCycle cycle,
            TestCase testCase,
            TestCaseVersion testCaseVersionRef,
            TestSuite suite,
            UUID automationRunId,
            int attemptNumber,
            ExecutionStatus status,
            String actualResult,
            String comments,
            Long durationMs,
            User executedBy
    ) {
        this.project = project;
        this.cycle = cycle;
        this.testCase = testCase;
        this.testCaseVersionRef = testCaseVersionRef;
        this.testCaseVersion = testCaseVersionRef.getVersionNumber();
        this.suite = suite;
        this.automationRunId = automationRunId;
        this.attemptNumber = attemptNumber;
        this.status = status;
        this.actualResult = actualResult;
        this.comments = comments;
        this.durationMs = durationMs;
        this.executedBy = executedBy;
    }

    public UUID getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public TestCycle getCycle() {
        return cycle;
    }

    public TestCase getTestCase() {
        return testCase;
    }

    public TestCaseVersion getTestCaseVersionRef() {
        return testCaseVersionRef;
    }

    public int getTestCaseVersion() {
        return testCaseVersion;
    }

    public TestSuite getSuite() {
        return suite;
    }

    public UUID getAutomationRunId() {
        return automationRunId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public String getActualResult() {
        return actualResult;
    }

    public String getComments() {
        return comments;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public User getExecutedBy() {
        return executedBy;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }
}
