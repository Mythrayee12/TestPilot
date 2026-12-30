package com.testpilot.testsuite.repository;

import com.testpilot.testsuite.entity.TestSuite;
import com.testpilot.testsuite.entity.TestSuiteStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestSuiteRepository extends JpaRepository<TestSuite, UUID> {

    @EntityGraph(attributePaths = {"assignee", "project"})
    @Query("SELECT ts FROM TestSuite ts WHERE ts.id = :id AND ts.project.id = :projectId")
    Optional<TestSuite> findDetailByIdAndProjectId(@Param("id") UUID id, @Param("projectId") UUID projectId);

    @EntityGraph(attributePaths = {"assignee", "project"})
    @Query(
            value = """
                    SELECT ts FROM TestSuite ts
                    WHERE ts.project.id = :projectId
                      AND (:status IS NULL OR ts.status = :status)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(ts.name) LIKE LOWER(CONCAT('%', :search, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(ts) FROM TestSuite ts
                    WHERE ts.project.id = :projectId
                      AND (:status IS NULL OR ts.status = :status)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(ts.name) LIKE LOWER(CONCAT('%', :search, '%')))
                    """
    )
    Page<TestSuite> searchSuites(
            @Param("projectId") UUID projectId,
            @Param("status") TestSuiteStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
