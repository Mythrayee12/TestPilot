package com.testpilot.automation.entity;

import com.testpilot.execution.entity.TestCycle;
import com.testpilot.project.entity.Project;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "automation_runs")
public class AutomationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "automation_client_id", nullable = false)
    private AutomationClient automationClient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cycle_id")
    private TestCycle cycle;

    @Column(name = "external_run_id", nullable = false, length = 200)
    private String externalRunId;

    @Column(name = "source_framework", nullable = false, length = 40)
    private String sourceFramework = "PLAYWRIGHT";

    @Column(name = "branch", length = 150)
    private String branch;

    @Column(name = "commit_sha", length = 64)
    private String commitSha;

    @Column(name = "environment", length = 80)
    private String environment;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "runner_metadata", columnDefinition = "jsonb")
    private Map<String, Object> runnerMetadata;

    @Column(name = "total_count", nullable = false)
    private int totalCount;

    @Column(name = "passed_count", nullable = false)
    private int passedCount;

    @Column(name = "failed_count", nullable = false)
    private int failedCount;

    @Column(name = "skipped_count", nullable = false)
    private int skippedCount;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt = Instant.now();

    protected AutomationRun() {
    }

    public AutomationRun(
            Project project,
            AutomationClient automationClient,
            TestCycle cycle,
            String externalRunId,
            String sourceFramework,
            String branch,
            String commitSha,
            String environment,
            Map<String, Object> runnerMetadata,
            int totalCount,
            int passedCount,
            int failedCount,
            int skippedCount,
            long durationMs
    ) {
        this.project = project;
        this.automationClient = automationClient;
        this.cycle = cycle;
        this.externalRunId = externalRunId;
        this.sourceFramework = sourceFramework;
        this.branch = branch;
        this.commitSha = commitSha;
        this.environment = environment;
        this.runnerMetadata = runnerMetadata;
        this.totalCount = totalCount;
        this.passedCount = passedCount;
        this.failedCount = failedCount;
        this.skippedCount = skippedCount;
        this.durationMs = durationMs;
    }

    public UUID getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public AutomationClient getAutomationClient() {
        return automationClient;
    }

    public TestCycle getCycle() {
        return cycle;
    }

    public String getExternalRunId() {
        return externalRunId;
    }

    public String getSourceFramework() {
        return sourceFramework;
    }

    public String getBranch() {
        return branch;
    }

    public String getCommitSha() {
        return commitSha;
    }

    public String getEnvironment() {
        return environment;
    }

    public Map<String, Object> getRunnerMetadata() {
        return runnerMetadata;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public int getPassedCount() {
        return passedCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public int getSkippedCount() {
        return skippedCount;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
