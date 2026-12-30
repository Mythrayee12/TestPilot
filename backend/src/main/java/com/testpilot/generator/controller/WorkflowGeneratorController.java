package com.testpilot.generator.controller;

import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromDiscoveryRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromOpenApiRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateWorkflowsResponse;
import com.testpilot.generator.service.DiscoveryWorkflowGeneratorService;
import com.testpilot.generator.service.OpenApiWorkflowGeneratorService;
import com.testpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/test-cases/generate")
@Tag(name = "Workflow Generator", description = "Auto-generate draft test cases and steps from OpenAPI specifications")
public class WorkflowGeneratorController {

    private final OpenApiWorkflowGeneratorService generatorService;
    private final DiscoveryWorkflowGeneratorService discoveryService;

    public WorkflowGeneratorController(
            OpenApiWorkflowGeneratorService generatorService,
            DiscoveryWorkflowGeneratorService discoveryService
    ) {
        this.generatorService = generatorService;
        this.discoveryService = discoveryService;
    }

    @PostMapping("/openapi")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Generate DRAFT test cases from an OpenAPI 3.x JSON specification")
    public ResponseEntity<GenerateWorkflowsResponse> generateFromOpenApi(
            @PathVariable UUID projectId,
            @Valid @RequestBody GenerateFromOpenApiRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(generatorService.generateFromOpenApi(projectId, request, principal));
    }

    @PostMapping("/discovery")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Generate DRAFT UI/E2E test cases from a Playwright URL discovery map")
    public ResponseEntity<GenerateWorkflowsResponse> generateFromDiscovery(
            @PathVariable UUID projectId,
            @Valid @RequestBody GenerateFromDiscoveryRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(discoveryService.generateFromDiscovery(projectId, request, principal));
    }
}
