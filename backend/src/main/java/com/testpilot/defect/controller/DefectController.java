package com.testpilot.defect.controller;

import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteRequest;
import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteResponse;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.service.ResourceDeletionService;
import com.testpilot.defect.dto.DefectDtos.AddDefectCommentRequest;
import com.testpilot.defect.dto.DefectDtos.CreateDefectRequest;
import com.testpilot.defect.dto.DefectDtos.DefectCommentResponse;
import com.testpilot.defect.dto.DefectDtos.DefectHistoryResponse;
import com.testpilot.defect.dto.DefectDtos.DefectResponse;
import com.testpilot.defect.dto.DefectDtos.TransitionDefectStatusRequest;
import com.testpilot.defect.dto.DefectDtos.UpdateDefectRequest;
import com.testpilot.defect.entity.DefectSeverity;
import com.testpilot.defect.entity.DefectStatus;
import com.testpilot.defect.service.DefectService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.entity.TestPriority;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/defects")
@Tag(name = "Defects", description = "Defect tracking, workflow state machine, comments, and history")
public class DefectController {

    private final DefectService defectService;
    private final ResourceDeletionService deletionService;

    public DefectController(DefectService defectService, ResourceDeletionService deletionService) {
        this.defectService = defectService;
        this.deletionService = deletionService;
    }

    @PostMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Report a defect (optionally linked to a failed/blocked execution)")
    public ResponseEntity<DefectResponse> create(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateDefectRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(defectService.createDefect(projectId, request, principal));
    }

    @GetMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Search and filter defects in a project")
    public ResponseEntity<PageResponse<DefectResponse>> list(
            @PathVariable UUID projectId,
            @RequestParam(required = false) DefectStatus status,
            @RequestParam(required = false) DefectSeverity severity,
            @RequestParam(required = false) TestPriority priority,
            @RequestParam(required = false) UUID moduleId,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ResponseEntity.ok(
                defectService.listDefects(projectId, status, severity, priority, moduleId, assigneeId, search, pageable)
        );
    }

    @GetMapping("/{defectId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Get defect details")
    public ResponseEntity<DefectResponse> get(
            @PathVariable UUID projectId,
            @PathVariable UUID defectId
    ) {
        return ResponseEntity.ok(defectService.getDefect(projectId, defectId));
    }

    @PutMapping("/{defectId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Update defect metadata and assignee")
    public ResponseEntity<DefectResponse> update(
            @PathVariable UUID projectId,
            @PathVariable UUID defectId,
            @Valid @RequestBody UpdateDefectRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(defectService.updateDefect(projectId, defectId, request, principal));
    }

    @PatchMapping("/{defectId}/status")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Transition defect status according to workflow rules (supports REOPENED)")
    public ResponseEntity<DefectResponse> transitionStatus(
            @PathVariable UUID projectId,
            @PathVariable UUID defectId,
            @Valid @RequestBody TransitionDefectStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(defectService.transitionStatus(projectId, defectId, request, principal));
    }

    @PostMapping("/{defectId}/comments")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Add a comment to a defect")
    public ResponseEntity<DefectCommentResponse> addComment(
            @PathVariable UUID projectId,
            @PathVariable UUID defectId,
            @Valid @RequestBody AddDefectCommentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(defectService.addComment(projectId, defectId, request, principal));
    }

    @GetMapping("/{defectId}/comments")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List defect comments")
    public ResponseEntity<List<DefectCommentResponse>> listComments(
            @PathVariable UUID projectId,
            @PathVariable UUID defectId
    ) {
        return ResponseEntity.ok(defectService.listComments(projectId, defectId));
    }

    @GetMapping("/{defectId}/history")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List immutable defect change history")
    public ResponseEntity<List<DefectHistoryResponse>> listHistory(
            @PathVariable UUID projectId,
            @PathVariable UUID defectId
    ) {
        return ResponseEntity.ok(defectService.listHistory(projectId, defectId));
    }

    @DeleteMapping("/{defectId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Delete a defect along with its comments and history")
    public ResponseEntity<Void> deleteDefect(
            @PathVariable UUID projectId,
            @PathVariable UUID defectId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        deletionService.deleteDefect(projectId, defectId, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk-delete")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Bulk delete defects")
    public ResponseEntity<BulkDeleteResponse> bulkDeleteDefects(
            @PathVariable UUID projectId,
            @Valid @RequestBody BulkDeleteRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(deletionService.bulkDeleteDefects(projectId, request.ids(), principal));
    }
}
