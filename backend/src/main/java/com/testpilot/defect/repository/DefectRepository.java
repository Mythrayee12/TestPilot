package com.testpilot.defect.repository;

import com.testpilot.defect.entity.Defect;
import com.testpilot.defect.entity.DefectSeverity;
import com.testpilot.defect.entity.DefectStatus;
import com.testpilot.testcase.entity.TestPriority;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DefectRepository extends JpaRepository<Defect, UUID> {

    @EntityGraph(attributePaths = {"project", "module", "reporter", "assignee", "testCase", "sourceExecution"})
    @Query("SELECT d FROM Defect d WHERE d.id = :id AND d.project.id = :projectId")
    Optional<Defect> findDetailByIdAndProjectId(@Param("id") UUID id, @Param("projectId") UUID projectId);

    Optional<Defect> findByIdAndProjectId(UUID id, UUID projectId);

    @Query(
            value = """
                    SELECT d.id FROM Defect d
                    WHERE d.project.id = :projectId
                      AND (:status IS NULL OR d.status = :status)
                      AND (:severity IS NULL OR d.severity = :severity)
                      AND (:priority IS NULL OR d.priority = :priority)
                      AND (:moduleId IS NULL OR d.module.id = :moduleId)
                      AND (:assigneeId IS NULL OR d.assignee.id = :assigneeId)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(d.title) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(d.defectKey) LIKE LOWER(CONCAT('%', :search, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(d) FROM Defect d
                    WHERE d.project.id = :projectId
                      AND (:status IS NULL OR d.status = :status)
                      AND (:severity IS NULL OR d.severity = :severity)
                      AND (:priority IS NULL OR d.priority = :priority)
                      AND (:moduleId IS NULL OR d.module.id = :moduleId)
                      AND (:assigneeId IS NULL OR d.assignee.id = :assigneeId)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(d.title) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(d.defectKey) LIKE LOWER(CONCAT('%', :search, '%')))
                    """
    )
    Page<UUID> findIdsByFilter(
            @Param("projectId") UUID projectId,
            @Param("status") DefectStatus status,
            @Param("severity") DefectSeverity severity,
            @Param("priority") TestPriority priority,
            @Param("moduleId") UUID moduleId,
            @Param("assigneeId") UUID assigneeId,
            @Param("search") String search,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"project", "module", "reporter", "assignee", "testCase"})
    @Query("SELECT d FROM Defect d WHERE d.id IN :ids")
    List<Defect> findAllDetailsByIdIn(@Param("ids") List<UUID> ids);

    @Query("SELECT d.severity, COUNT(d) FROM Defect d WHERE d.project.id = :projectId GROUP BY d.severity")
    List<Object[]> countBySeverity(@Param("projectId") UUID projectId);

    @Query("SELECT d.status, COUNT(d) FROM Defect d WHERE d.project.id = :projectId GROUP BY d.status")
    List<Object[]> countByStatus(@Param("projectId") UUID projectId);

    @Query("""
            SELECT COALESCE(m.name, 'Unassigned'), COUNT(d)
            FROM Defect d LEFT JOIN d.module m
            WHERE d.project.id = :projectId
            GROUP BY m.name
            ORDER BY COUNT(d) DESC
            """)
    List<Object[]> countByModule(@Param("projectId") UUID projectId);

    long countByProjectId(UUID projectId);

    @Query("SELECT d FROM Defect d WHERE d.project.id = :projectId AND d.resolvedAt IS NOT NULL")
    List<Defect> findResolvedDefects(@Param("projectId") UUID projectId);
}
