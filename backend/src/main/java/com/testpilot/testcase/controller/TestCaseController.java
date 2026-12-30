package com.testpilot.testcase.controller;

import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteRequest;
import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteResponse;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.service.ResourceDeletionService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.dto.TestCaseDtos.CreateTestCaseRequest;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseDetailResponse;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseSummaryResponse;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseVersionResponse;
import com.testpilot.testcase.dto.TestCaseDtos.UpdateTestCaseRequest;
import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestType;
import com.testpilot.testcase.service.TestCaseService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/test-cases")
@Tag(name = "Test Cases", description = "Test case authoring, steps, duplication, archiving, and version history")
public class TestCaseController {

    private final TestCaseService testCaseService;
    private final ResourceDeletionService deletionService;

    public TestCaseController(TestCaseService testCaseService, ResourceDeletionService deletionService) {
        this.testCaseService = testCaseService;
        this.deletionService = deletionService;
    }

    @PostMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Create a test case with steps and initial version snapshot")
    public ResponseEntity<TestCaseDetailResponse> create(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateTestCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(testCaseService.createTestCase(projectId, request, principal));
    }

    @GetMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List/search/filter test cases in a project")
    public ResponseEntity<PageResponse<TestCaseSummaryResponse>> list(
            @PathVariable UUID projectId,
            @RequestParam(required = false) TestCaseStatus status,
            @RequestParam(required = false) TestPriority priority,
            @RequestParam(required = false) TestType testType,
            @RequestParam(required = false) UUID moduleId,
            @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ResponseEntity.ok(
                testCaseService.listTestCases(projectId, status, priority, testType, moduleId, search, pageable)
        );
    }

    @GetMapping("/{testCaseId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get test case details including ordered steps")
    public ResponseEntity<TestCaseDetailResponse> get(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId
    ) {
        return ResponseEntity.ok(testCaseService.getTestCase(projectId, testCaseId));
    }

    @PutMapping("/{testCaseId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Update a test case and record a new version snapshot")
    public ResponseEntity<TestCaseDetailResponse> update(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId,
            @Valid @RequestBody UpdateTestCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(testCaseService.updateTestCase(projectId, testCaseId, request, principal));
    }

    @PostMapping("/{testCaseId}/duplicate")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Duplicate an existing test case as a new draft")
    public ResponseEntity<TestCaseDetailResponse> duplicate(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(testCaseService.duplicateTestCase(projectId, testCaseId, principal));
    }

    @PostMapping("/{testCaseId}/archive")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Archive a test case (preserves historical executions)")
    public ResponseEntity<TestCaseDetailResponse> archive(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(testCaseService.archiveTestCase(projectId, testCaseId, principal));
    }

    @GetMapping("/{testCaseId}/versions")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get immutable version history of a test case")
    public ResponseEntity<List<TestCaseVersionResponse>> versions(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId
    ) {
        return ResponseEntity.ok(testCaseService.getVersionHistory(projectId, testCaseId));
    }

    @DeleteMapping("/{testCaseId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Delete a test case without execution history")
    public ResponseEntity<Void> delete(
            @PathVariable UUID projectId,
            @PathVariable UUID testCaseId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        deletionService.deleteTestCase(projectId, testCaseId, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk-delete")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Bulk delete test cases without execution history")
    public ResponseEntity<BulkDeleteResponse> bulkDelete(
            @PathVariable UUID projectId,
            @Valid @RequestBody BulkDeleteRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(deletionService.bulkDeleteTestCases(projectId, request.ids(), principal));
    }
}
