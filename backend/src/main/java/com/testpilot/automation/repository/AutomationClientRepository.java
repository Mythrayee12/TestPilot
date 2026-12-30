package com.testpilot.automation.repository;

import com.testpilot.automation.entity.AutomationClient;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AutomationClientRepository extends JpaRepository<AutomationClient, UUID> {

    @EntityGraph(attributePaths = "project")
    Optional<AutomationClient> findByApiKeyHash(String apiKeyHash);

    List<AutomationClient> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    Optional<AutomationClient> findByIdAndProjectId(UUID id, UUID projectId);
}
