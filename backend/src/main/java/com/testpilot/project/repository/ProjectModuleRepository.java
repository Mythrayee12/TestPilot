package com.testpilot.project.repository;

import com.testpilot.project.entity.ProjectModule;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectModuleRepository extends JpaRepository<ProjectModule, UUID> {

    List<ProjectModule> findByProjectIdOrderByNameAsc(UUID projectId);

    Optional<ProjectModule> findByIdAndProjectId(UUID id, UUID projectId);

    boolean existsByProjectIdAndSlug(UUID projectId, String slug);
}
