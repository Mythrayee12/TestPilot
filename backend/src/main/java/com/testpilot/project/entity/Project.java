package com.testpilot.project.entity;

import com.testpilot.common.entity.BaseAuditableEntity;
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
@Table(name = "projects")
public class Project extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_key", nullable = false, unique = true, length = 16)
    private String projectKey;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ProjectStatus status = ProjectStatus.ACTIVE;

    @Column(name = "next_case_number", nullable = false)
    private int nextCaseNumber = 1;

    @Column(name = "next_defect_number", nullable = false)
    private int nextDefectNumber = 1;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "archived_by")
    private UUID archivedBy;

    @Column(name = "created_by")
    private UUID createdBy;

    protected Project() {
    }

    public Project(String projectKey, String name, String description, User owner, UUID createdBy) {
        this.projectKey = projectKey;
        this.name = name;
        this.description = description;
        this.owner = owner;
        this.createdBy = createdBy;
    }

    public UUID getId() {
        return id;
    }

    public String getProjectKey() {
        return projectKey;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public int getNextCaseNumber() {
        return nextCaseNumber;
    }

    public int getNextDefectNumber() {
        return nextDefectNumber;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public UUID getArchivedBy() {
        return archivedBy;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public boolean isArchived() {
        return status == ProjectStatus.ARCHIVED;
    }

    public void archive(UUID actorId, Instant now) {
        this.status = ProjectStatus.ARCHIVED;
        this.archivedAt = now;
        this.archivedBy = actorId;
    }

    public void restore() {
        this.status = ProjectStatus.ACTIVE;
        this.archivedAt = null;
        this.archivedBy = null;
    }
}
