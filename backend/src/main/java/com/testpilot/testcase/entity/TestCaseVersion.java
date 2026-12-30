package com.testpilot.testcase.entity;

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
@Table(name = "test_case_versions")
public class TestCaseVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_case_id", nullable = false)
    private TestCase testCase;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> snapshotJson;

    @Column(name = "change_summary", length = 500)
    private String changeSummary;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected TestCaseVersion() {
    }

    public TestCaseVersion(
            TestCase testCase,
            int versionNumber,
            Map<String, Object> snapshotJson,
            String changeSummary,
            UUID createdBy
    ) {
        this.testCase = testCase;
        this.versionNumber = versionNumber;
        this.snapshotJson = snapshotJson;
        this.changeSummary = changeSummary;
        this.createdBy = createdBy;
    }

    public UUID getId() {
        return id;
    }

    public TestCase getTestCase() {
        return testCase;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public Map<String, Object> getSnapshotJson() {
        return snapshotJson;
    }

    public String getChangeSummary() {
        return changeSummary;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
