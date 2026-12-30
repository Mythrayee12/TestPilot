package com.testpilot.testcase.repository;

import com.testpilot.testcase.entity.TestCase;
import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestCaseRepository extends JpaRepository<TestCase, UUID> {

    @EntityGraph(attributePaths = {"steps", "module", "project"})
    @Query("SELECT tc FROM TestCase tc WHERE tc.id = :id AND tc.project.id = :projectId")
    Optional<TestCase> findDetailByIdAndProjectId(@Param("id") UUID id, @Param("projectId") UUID projectId);

    Optional<TestCase> findByProjectIdAndCaseKeyIgnoreCase(UUID projectId, String caseKey);

    Optional<TestCase> findByIdAndProjectId(UUID id, UUID projectId);

    @Query(
            value = """
                    SELECT tc.id FROM TestCase tc
                    WHERE tc.project.id = :projectId
                      AND (:status IS NULL OR tc.status = :status)
                      AND (:priority IS NULL OR tc.priority = :priority)
                      AND (:testType IS NULL OR tc.testType = :testType)
                      AND (:moduleId IS NULL OR tc.module.id = :moduleId)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(tc.title) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(tc.caseKey) LIKE LOWER(CONCAT('%', :search, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(tc) FROM TestCase tc
                    WHERE tc.project.id = :projectId
                      AND (:status IS NULL OR tc.status = :status)
                      AND (:priority IS NULL OR tc.priority = :priority)
                      AND (:testType IS NULL OR tc.testType = :testType)
                      AND (:moduleId IS NULL OR tc.module.id = :moduleId)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(tc.title) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(tc.caseKey) LIKE LOWER(CONCAT('%', :search, '%')))
                    """
    )
    Page<UUID> findIdsByFilter(
            @Param("projectId") UUID projectId,
            @Param("status") TestCaseStatus status,
            @Param("priority") TestPriority priority,
            @Param("testType") TestType testType,
            @Param("moduleId") UUID moduleId,
            @Param("search") String search,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"module", "project"})
    @Query("SELECT tc FROM TestCase tc WHERE tc.id IN :ids")
    List<TestCase> findAllWithModuleByIdIn(@Param("ids") List<UUID> ids);

    long countByProjectIdAndStatusNot(UUID projectId, TestCaseStatus excludedStatus);

    long countByProjectId(UUID projectId);

    long countByProjectIdAndStatus(UUID projectId, TestCaseStatus status);
}
