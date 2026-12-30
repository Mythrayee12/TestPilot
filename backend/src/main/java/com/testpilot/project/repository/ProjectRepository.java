package com.testpilot.project.repository;

import com.testpilot.project.entity.Project;
import com.testpilot.project.entity.ProjectStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    boolean existsByProjectKeyIgnoreCase(String projectKey);

    Optional<Project> findByProjectKeyIgnoreCase(String projectKey);

    @EntityGraph(attributePaths = "owner")
    @Query("SELECT p FROM Project p WHERE p.id = :id")
    Optional<Project> findByIdWithOwner(@Param("id") UUID id);

    @EntityGraph(attributePaths = "owner")
    @Query(
            value = """
                    SELECT p FROM Project p
                    WHERE (:status IS NULL OR p.status = :status)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(p.projectKey) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:isAdmin = TRUE OR EXISTS (
                           SELECT 1 FROM ProjectMember pm
                           WHERE pm.project.id = p.id AND pm.user.id = :userId
                      ))
                    """,
            countQuery = """
                    SELECT COUNT(p) FROM Project p
                    WHERE (:status IS NULL OR p.status = :status)
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(p.projectKey) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:isAdmin = TRUE OR EXISTS (
                           SELECT 1 FROM ProjectMember pm
                           WHERE pm.project.id = p.id AND pm.user.id = :userId
                      ))
                    """
    )
    Page<Project> searchProjects(
            @Param("userId") UUID userId,
            @Param("isAdmin") boolean isAdmin,
            @Param("status") ProjectStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    /**
     * Atomically reserves the next sequential test case number for a project (race-free under concurrency).
     */
    @Query(
            value = """
                    UPDATE projects
                    SET next_case_number = next_case_number + 1
                    WHERE id = :projectId
                    RETURNING next_case_number - 1
                    """,
            nativeQuery = true
    )
    Integer allocateNextCaseNumber(@Param("projectId") UUID projectId);

    /**
     * Atomically reserves the next sequential defect number for a project (race-free under concurrency).
     */
    @Query(
            value = """
                    UPDATE projects
                    SET next_defect_number = next_defect_number + 1
                    WHERE id = :projectId
                    RETURNING next_defect_number - 1
                    """,
            nativeQuery = true
    )
    Integer allocateNextDefectNumber(@Param("projectId") UUID projectId);
}
