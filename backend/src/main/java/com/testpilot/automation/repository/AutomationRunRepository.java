package com.testpilot.automation.repository;

import com.testpilot.automation.entity.AutomationRun;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AutomationRunRepository extends JpaRepository<AutomationRun, UUID> {

    boolean existsByAutomationClientIdAndExternalRunId(UUID automationClientId, String externalRunId);

    Optional<AutomationRun> findByAutomationClientIdAndExternalRunId(UUID automationClientId, String externalRunId);

    @EntityGraph(attributePaths = {"cycle", "automationClient"})
    List<AutomationRun> findTop20ByProjectIdOrderByReceivedAtDesc(UUID projectId);
}
