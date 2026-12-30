package com.testpilot.defect.entity;

import com.testpilot.common.entity.BaseAuditableEntity;
import com.testpilot.execution.entity.TestExecution;
import com.testpilot.project.entity.Project;
import com.testpilot.project.entity.ProjectModule;
import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.entity.TestPriority;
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
@Table(name = "defects")
public class Defect extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id")
    private ProjectModule module;

    @Column(name = "defect_key", nullable = false, length = 40)
    private String defectKey;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private DefectSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private TestPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private DefectStatus status = DefectStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_execution_id")
    private TestExecution sourceExecution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_case_id")
    private TestCase testCase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @Column(name = "reopen_count", nullable = false)
    private int reopenCount = 0;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    protected Defect() {
    }

    public Defect(
            Project project,
            ProjectModule module,
            String defectKey,
            String title,
            String description,
            DefectSeverity severity,
            TestPriority priority,
            TestExecution sourceExecution,
            TestCase testCase,
            User reporter,
            User assignee
    ) {
        this.project = project;
        this.module = module;
        this.defectKey = defectKey;
        this.title = title;
        this.description = description;
        this.severity = severity;
        this.priority = priority;
        this.sourceExecution = sourceExecution;
        this.testCase = testCase;
        this.reporter = reporter;
        this.assignee = assignee;
    }

    public UUID getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public ProjectModule getModule() {
        return module;
    }

    public void setModule(ProjectModule module) {
        this.module = module;
    }

    public String getDefectKey() {
        return defectKey;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public DefectSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(DefectSeverity severity) {
        this.severity = severity;
    }

    public TestPriority getPriority() {
        return priority;
    }

    public void setPriority(TestPriority priority) {
        this.priority = priority;
    }

    public DefectStatus getStatus() {
        return status;
    }

    public void setStatus(DefectStatus status) {
        this.status = status;
    }

    public TestExecution getSourceExecution() {
        return sourceExecution;
    }

    public TestCase getTestCase() {
        return testCase;
    }

    public User getReporter() {
        return reporter;
    }

    public User getAssignee() {
        return assignee;
    }

    public void setAssignee(User assignee) {
        this.assignee = assignee;
    }

    public int getReopenCount() {
        return reopenCount;
    }

    public void incrementReopenCount() {
        this.reopenCount += 1;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(Instant closedAt) {
        this.closedAt = closedAt;
    }
}
