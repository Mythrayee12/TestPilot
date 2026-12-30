package com.testpilot.execution.repository;

import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.entity.TestExecution;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestExecutionRepository extends JpaRepository<TestExecution, UUID> {

    @Query("SELECT COALESCE(MAX(e.attemptNumber), 0) FROM TestExecution e WHERE e.cycle.id = :cycleId AND e.testCase.id = :testCaseId")
    int findMaxAttemptNumber(@Param("cycleId") UUID cycleId, @Param("testCaseId") UUID testCaseId);

    @EntityGraph(attributePaths = {"testCase", "executedBy", "suite", "cycle"})
    @Query("SELECT e FROM TestExecution e WHERE e.id = :id AND e.project.id = :projectId")
    Optional<TestExecution> findDetailByIdAndProjectId(@Param("id") UUID id, @Param("projectId") UUID projectId);

    @Query(
            value = """
                    SELECT e.id FROM TestExecution e
                    WHERE e.project.id = :projectId
                      AND e.cycle.id = :cycleId
                      AND (:status IS NULL OR e.status = :status)
                      AND (:testCaseId IS NULL OR e.testCase.id = :testCaseId)
                    ORDER BY e.executedAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(e) FROM TestExecution e
                    WHERE e.project.id = :projectId
                      AND e.cycle.id = :cycleId
                      AND (:status IS NULL OR e.status = :status)
                      AND (:testCaseId IS NULL OR e.testCase.id = :testCaseId)
                    """
    )
    Page<UUID> findIdsByCycle(
            @Param("projectId") UUID projectId,
            @Param("cycleId") UUID cycleId,
            @Param("status") ExecutionStatus status,
            @Param("testCaseId") UUID testCaseId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"testCase", "executedBy", "suite", "cycle"})
    @Query("SELECT e FROM TestExecution e WHERE e.id IN :ids")
    List<TestExecution> findAllDetailsByIdIn(@Param("ids") List<UUID> ids);

    @EntityGraph(attributePaths = {"testCase", "executedBy", "cycle"})
    @Query("SELECT e FROM TestExecution e WHERE e.project.id = :projectId AND e.testCase.id = :testCaseId ORDER BY e.executedAt DESC")
    List<TestExecution> findHistoryByTestCase(@Param("projectId") UUID projectId, @Param("testCaseId") UUID testCaseId);

    @Query("SELECT e.status, COUNT(e) FROM TestExecution e WHERE e.cycle.id = :cycleId GROUP BY e.status")
    List<Object[]> countStatusesByCycle(@Param("cycleId") UUID cycleId);

    @Query("SELECT e.status, COUNT(e) FROM TestExecution e WHERE e.project.id = :projectId GROUP BY e.status")
    List<Object[]> countStatusesByProject(@Param("projectId") UUID projectId);

    @Query("""
            SELECT e.testCase.id, e.testCase.caseKey, e.testCase.title, e.status, e.executedAt
            FROM TestExecution e
            WHERE e.project.id = :projectId
            ORDER BY e.testCase.id, e.executedAt ASC
            """)
    List<Object[]> findAllStatusesOrderedForInsights(@Param("projectId") UUID projectId);

    @Query("""
            SELECT e.cycle.id, e.cycle.name, e.cycle.startDate, e.status, COUNT(e)
            FROM TestExecution e
            WHERE e.project.id = :projectId
            GROUP BY e.cycle.id, e.cycle.name, e.cycle.startDate, e.status
            ORDER BY e.cycle.startDate ASC NULLS LAST, e.cycle.name ASC
            """)
    List<Object[]> countCycleStatusTrends(@Param("projectId") UUID projectId);
}
