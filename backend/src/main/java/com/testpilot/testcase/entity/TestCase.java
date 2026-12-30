package com.testpilot.testcase.entity;

import com.testpilot.common.entity.BaseAuditableEntity;
import com.testpilot.project.entity.Project;
import com.testpilot.project.entity.ProjectModule;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "test_cases")
public class TestCase extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id")
    private ProjectModule module;

    @Column(name = "case_key", nullable = false, length = 40)
    private String caseKey;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "preconditions")
    private String preconditions;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private TestPriority priority = TestPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_type", nullable = false, length = 30)
    private TestType testType = TestType.FUNCTIONAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TestCaseStatus status = TestCaseStatus.ACTIVE;

    @Column(name = "current_version", nullable = false)
    private int currentVersion = 1;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "archived_by")
    private UUID archivedBy;

    @OneToMany(mappedBy = "testCase", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("stepNumber ASC")
    private List<TestStep> steps = new ArrayList<>();

    protected TestCase() {
    }

    public TestCase(
            Project project,
            ProjectModule module,
            String caseKey,
            String title,
            String description,
            String preconditions,
            TestPriority priority,
            TestType testType,
            TestCaseStatus status,
            UUID createdBy
    ) {
        this.project = project;
        this.module = module;
        this.caseKey = caseKey;
        this.title = title;
        this.description = description;
        this.preconditions = preconditions;
        this.priority = priority;
        this.testType = testType;
        this.status = status;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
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

    public String getCaseKey() {
        return caseKey;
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

    public String getPreconditions() {
        return preconditions;
    }

    public void setPreconditions(String preconditions) {
        this.preconditions = preconditions;
    }

    public TestPriority getPriority() {
        return priority;
    }

    public void setPriority(TestPriority priority) {
        this.priority = priority;
    }

    public TestType getTestType() {
        return testType;
    }

    public void setTestType(TestType testType) {
        this.testType = testType;
    }

    public TestCaseStatus getStatus() {
        return status;
    }

    public void setStatus(TestCaseStatus status) {
        this.status = status;
    }

    public int getCurrentVersion() {
        return currentVersion;
    }

    public void incrementVersion() {
        this.currentVersion += 1;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(UUID updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public UUID getArchivedBy() {
        return archivedBy;
    }

    public List<TestStep> getSteps() {
        return steps;
    }

    public boolean isArchived() {
        return status == TestCaseStatus.ARCHIVED;
    }

    public void archive(UUID actorId, Instant now) {
        this.status = TestCaseStatus.ARCHIVED;
        this.archivedAt = now;
        this.archivedBy = actorId;
        this.updatedBy = actorId;
    }

    public void addStep(int stepNumber, String action, String testData, String expectedResult) {
        this.steps.add(new TestStep(this, stepNumber, action, testData, expectedResult));
    }

    public void clearSteps() {
        this.steps.clear();
    }
}
