package com.testpilot.execution.controller;

import com.testpilot.common.dto.PageResponse;
import com.testpilot.execution.dto.ExecutionDtos.CreateTestCycleRequest;
import com.testpilot.execution.dto.ExecutionDtos.RecordExecutionRequest;
import com.testpilot.execution.dto.ExecutionDtos.TestCycleResponse;
import com.testpilot.execution.dto.ExecutionDtos.TestExecutionResponse;
import com.testpilot.execution.dto.ExecutionDtos.UpdateTestCycleRequest;
import com.testpilot.execution.entity.ExecutionStatus;
import com.testpilot.execution.entity.TestCycleStatus;
import com.testpilot.execution.service.ExecutionService;
import com.testpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@Tag(name = "Test Execution", description = "Test cycles and append-only execution results")
public class ExecutionController {

    private final ExecutionService executionService;

    public ExecutionController(ExecutionService executionService) {
        this.executionService = executionService;
    }

    @PostMapping("/test-cycles")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Create a test execution cycle")
    public ResponseEntity<TestCycleResponse> createCycle(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateTestCycleRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(executionService.createCycle(projectId, request, principal));
    }

    @GetMapping("/test-cycles")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List test execution cycles")
    public ResponseEntity<PageResponse<TestCycleResponse>> listCycles(
            @PathVariable UUID projectId,
            @RequestParam(required = false) TestCycleStatus status,
            @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ResponseEntity.ok(executionService.listCycles(projectId, status, search, pageable));
    }

    @GetMapping("/test-cycles/{cycleId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get cycle details with live execution status breakdown")
    public ResponseEntity<TestCycleResponse> getCycle(
            @PathVariable UUID projectId,
            @PathVariable UUID cycleId
    ) {
        return ResponseEntity.ok(executionService.getCycle(projectId, cycleId));
    }

    @PutMapping("/test-cycles/{cycleId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Update a test execution cycle")
    public ResponseEntity<TestCycleResponse> updateCycle(
            @PathVariable UUID projectId,
            @PathVariable UUID cycleId,
            @Valid @RequestBody UpdateTestCycleRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(executionService.updateCycle(projectId, cycleId, request, principal));
    }

    @PostMapping("/test-cycles/{cycleId}/executions")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Record a test execution result (append-only history)")
    public ResponseEntity<TestExecutionResponse> recordExecution(
            @PathVariable UUID projectId,
            @PathVariable UUID cycleId,
            @Valid @RequestBody RecordExecutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(executionService.recordExecution(projectId, cycleId, request, principal));
    }

    @GetMapping("/test-cycles/{cycleId}/executions")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List execution records for a cycle")
    public ResponseEntity<PageResponse<TestExecutionResponse>> listExecutions(
            @PathVariable UUID projectId,
            @PathVariable UUID cycleId,
            @RequestParam(required = false) ExecutionStatus status,
            @RequestParam(required = false) UUID testCaseId,
            @ParameterObject @PageableDefault(size = 30) Pageable pageable
    ) {
        return ResponseEntity.ok(executionService.listCycleExecutions(projectId, cycleId, status, testCaseId, pageable));
    }

    @GetMapping("/test-cases/{testCaseId}/executions")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get historical execution results for a test case")
    public ResponseEntity<List<TestExecutionResponse>> getTestCaseHistory(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId
    ) {
        return ResponseEntity.ok(executionService.getTestCaseHistory(projectId, testCaseId));
    }
}
