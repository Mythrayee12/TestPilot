package com.testpilot.project.repository;

import com.testpilot.project.entity.ProjectMember;
import com.testpilot.project.entity.ProjectRole;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    boolean existsByProjectIdAndUserIdAndProjectRoleIn(UUID projectId, UUID userId, Collection<ProjectRole> roles);

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    @EntityGraph(attributePaths = "user")
    @Query("SELECT pm FROM ProjectMember pm WHERE pm.project.id = :projectId ORDER BY pm.joinedAt ASC")
    List<ProjectMember> findAllByProjectIdWithUser(@Param("projectId") UUID projectId);

    long countByProjectId(UUID projectId);
}
