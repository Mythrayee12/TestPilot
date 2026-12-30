package com.testpilot.execution.repository;

import com.testpilot.execution.entity.TestCycle;
import com.testpilot.execution.entity.TestCycleStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestCycleRepository extends JpaRepository<TestCycle, UUID> {

    @EntityGraph(attributePaths = {"suites", "project"})
    @Query("SELECT c FROM TestCycle c WHERE c.id = :id AND c.project.id = :projectId")
    Optional<TestCycle> findDetailByIdAndProjectId(@Param("id") UUID id, @Param("projectId") UUID projectId);

    Optional<TestCycle> findByIdAndProjectId(UUID id, UUID projectId);

    @Query(
            value = """
                    SELECT c FROM TestCycle c
                    WHERE c.project.id = :projectId
                      AND (:status IS NULL OR c.status = :status)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(c) FROM TestCycle c
                    WHERE c.project.id = :projectId
                      AND (:status IS NULL OR c.status = :status)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%')))
                    """
    )
    Page<TestCycle> searchCycles(
            @Param("projectId") UUID projectId,
            @Param("status") TestCycleStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
