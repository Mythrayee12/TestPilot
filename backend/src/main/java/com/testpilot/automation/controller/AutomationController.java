package com.testpilot.automation.controller;

import com.testpilot.automation.dto.AutomationDtos.AutomationClientCreatedResponse;
import com.testpilot.automation.dto.AutomationDtos.AutomationClientResponse;
import com.testpilot.automation.dto.AutomationDtos.AutomationRunResponse;
import com.testpilot.automation.dto.AutomationDtos.CreateAutomationClientRequest;
import com.testpilot.automation.dto.AutomationDtos.IngestAutomationRunRequest;
import com.testpilot.automation.service.AutomationService;
import com.testpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Automation", description = "Automation API keys and idempotent Playwright test result ingestion")
public class AutomationController {

    private final AutomationService automationService;

    public AutomationController(AutomationService automationService) {
        this.automationService = automationService;
    }

    @PostMapping("/projects/{projectId}/automation-clients")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Create an automation API client (raw key returned ONCE)")
    public ResponseEntity<AutomationClientCreatedResponse> createClient(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateAutomationClientRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(automationService.createClient(projectId, request, principal));
    }

    @GetMapping("/projects/{projectId}/automation-clients")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List automation clients for a project")
    public ResponseEntity<List<AutomationClientResponse>> listClients(@PathVariable UUID projectId) {
        return ResponseEntity.ok(automationService.listClients(projectId));
    }

    @PatchMapping("/projects/{projectId}/automation-clients/{clientId}/status")
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "Enable or revoke an automation client")
    public ResponseEntity<AutomationClientResponse> setClientStatus(
            @PathVariable UUID projectId,
            @PathVariable UUID clientId,
            @RequestParam boolean enabled,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(automationService.setClientEnabled(projectId, clientId, enabled, principal));
    }

    @GetMapping("/projects/{projectId}/automation-runs")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List recent Playwright automation runs ingested for a project")
    public ResponseEntity<List<AutomationRunResponse>> listRuns(@PathVariable UUID projectId) {
        return ResponseEntity.ok(automationService.listRuns(projectId));
    }

    @PostMapping("/automation/runs")
    @SecurityRequirements
    @Operation(summary = "Ingest Playwright execution results (authenticates via X-API-Key header)")
    public ResponseEntity<AutomationRunResponse> ingestRun(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @Valid @RequestBody IngestAutomationRunRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(automationService.ingestRun(apiKey, request));
    }
}
