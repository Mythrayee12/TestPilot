package com.testpilot.testsuite.controller;

import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteRequest;
import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteResponse;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.service.ResourceDeletionService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testsuite.dto.TestSuiteDtos.AddSuiteCaseRequest;
import com.testpilot.testsuite.dto.TestSuiteDtos.CreateTestSuiteRequest;
import com.testpilot.testsuite.dto.TestSuiteDtos.ReorderSuiteCasesRequest;
import com.testpilot.testsuite.dto.TestSuiteDtos.TestSuiteDetailResponse;
import com.testpilot.testsuite.dto.TestSuiteDtos.TestSuiteSummaryResponse;
import com.testpilot.testsuite.dto.TestSuiteDtos.UpdateTestSuiteRequest;
import com.testpilot.testsuite.entity.TestSuiteStatus;
import com.testpilot.testsuite.service.TestSuiteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/projects/{projectId}/test-suites")
@Tag(name = "Test Suites", description = "Test suite organization, ordering, and member assignment")
public class TestSuiteController {

    private final TestSuiteService testSuiteService;
    private final ResourceDeletionService deletionService;

    public TestSuiteController(TestSuiteService testSuiteService, ResourceDeletionService deletionService) {
        this.testSuiteService = testSuiteService;
        this.deletionService = deletionService;
    }

    @PostMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Create a test suite")
    public ResponseEntity<TestSuiteDetailResponse> create(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateTestSuiteRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(testSuiteService.createSuite(projectId, request, principal));
    }

    @GetMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List test suites in a project")
    public ResponseEntity<PageResponse<TestSuiteSummaryResponse>> list(
            @PathVariable UUID projectId,
            @RequestParam(required = false) TestSuiteStatus status,
            @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ResponseEntity.ok(testSuiteService.listSuites(projectId, status, search, pageable));
    }

    @GetMapping("/{suiteId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get suite details with ordered test cases")
    public ResponseEntity<TestSuiteDetailResponse> get(
            @PathVariable UUID projectId,
            @PathVariable UUID suiteId
    ) {
        return ResponseEntity.ok(testSuiteService.getSuite(projectId, suiteId));
    }

    @PutMapping("/{suiteId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Update a test suite")
    public ResponseEntity<TestSuiteDetailResponse> update(
            @PathVariable UUID projectId,
            @PathVariable UUID suiteId,
            @Valid @RequestBody UpdateTestSuiteRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(testSuiteService.updateSuite(projectId, suiteId, request, principal));
    }

    @PostMapping("/{suiteId}/archive")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Archive a test suite")
    public ResponseEntity<TestSuiteDetailResponse> archive(
            @PathVariable UUID projectId,
            @PathVariable UUID suiteId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(testSuiteService.archiveSuite(projectId, suiteId, principal));
    }

    @PostMapping("/{suiteId}/cases")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Add a test case to a suite")
    public ResponseEntity<TestSuiteDetailResponse> addCase(
            @PathVariable UUID projectId,
            @PathVariable UUID suiteId,
            @Valid @RequestBody AddSuiteCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(testSuiteService.addTestCase(projectId, suiteId, request.testCaseId(), principal));
    }

    @DeleteMapping("/{suiteId}/cases/{testCaseId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Remove a test case from a suite")
    public ResponseEntity<TestSuiteDetailResponse> removeCase(
            @PathVariable UUID projectId,
            @PathVariable UUID suiteId,
            @PathVariable UUID testCaseId
    ) {
        return ResponseEntity.ok(testSuiteService.removeTestCase(projectId, suiteId, testCaseId));
    }

    @PutMapping("/{suiteId}/cases/reorder")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Reorder test cases within a suite")
    public ResponseEntity<TestSuiteDetailResponse> reorderCases(
            @PathVariable UUID projectId,
            @PathVariable UUID suiteId,
            @Valid @RequestBody ReorderSuiteCasesRequest request
    ) {
        return ResponseEntity.ok(testSuiteService.reorderTestCases(projectId, suiteId, request.orderedTestCaseIds()));
    }

    @DeleteMapping("/{suiteId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Delete a test suite not linked to any cycle")
    public ResponseEntity<Void> deleteSuite(
            @PathVariable UUID projectId,
            @PathVariable UUID suiteId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        deletionService.deleteTestSuite(projectId, suiteId, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk-delete")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Bulk delete test suites not linked to any cycle")
    public ResponseEntity<BulkDeleteResponse> bulkDeleteSuites(
            @PathVariable UUID projectId,
            @Valid @RequestBody BulkDeleteRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(deletionService.bulkDeleteTestSuites(projectId, request.ids(), principal));
    }
}
