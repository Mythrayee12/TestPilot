package com.testpilot.generator.controller;

import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromAiRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromDiscoveryRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromOpenApiRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateScriptRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateScriptResponse;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateWorkflowsResponse;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.RunScriptRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.RunScriptResponse;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import com.testpilot.generator.service.AiWorkflowGeneratorService;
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
    private final AiWorkflowGeneratorService aiService;
    private final String runnerUrl;

    public WorkflowGeneratorController(
            OpenApiWorkflowGeneratorService generatorService,
            DiscoveryWorkflowGeneratorService discoveryService,
            AiWorkflowGeneratorService aiService,
            @Value("${app.runner.url:http://localhost:4100}") String runnerUrl
    ) {
        this.generatorService = generatorService;
        this.discoveryService = discoveryService;
        this.aiService = aiService;
        this.runnerUrl = runnerUrl;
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

    @PostMapping("/ai")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Generate DRAFT test cases from a plain-English prompt using a configured OpenAI-compatible LLM")
    public ResponseEntity<GenerateWorkflowsResponse> generateFromAi(
            @PathVariable UUID projectId,
            @Valid @RequestBody GenerateFromAiRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(aiService.generateFromAi(projectId, request, principal));
    }

    @PostMapping("/ai/playwright-script/{testCaseId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Generate a runnable Playwright .spec.ts script for a test case using the configured LLM")
    public ResponseEntity<GenerateScriptResponse> generatePlaywrightScript(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId,
            @RequestBody(required = false) GenerateScriptRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(aiService.generatePlaywrightScript(projectId, testCaseId, request, principal));
    }

    @PostMapping("/run-script")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Execute a Playwright .spec.ts script in the isolated runner container")
    public ResponseEntity<RunScriptResponse> runPlaywrightScript(
            @PathVariable UUID projectId,
            @Valid @RequestBody RunScriptRequest request
    ) {
        String endpoint = runnerUrl.replaceAll("/+$", "") + "/run";
        try {
            RunScriptResponse response = RestClient.builder().build()
                    .post()
                    .uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "script", request.script(),
                            "filename", request.filename() == null ? "test.spec.ts" : request.filename()
                    ))
                    .retrieve()
                    .body(RunScriptResponse.class);
            if (response == null) {
                throw new BusinessRuleException("Runner returned an empty response");
            }
            return ResponseEntity.ok(response);
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessRuleException(
                    "Could not reach Playwright runner service (" + endpoint + "): " + ex.getMessage()
            );
        }
    }
}
