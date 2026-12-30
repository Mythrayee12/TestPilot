package com.testpilot.audit.controller;

import com.testpilot.audit.dto.AuditLogResponse;
import com.testpilot.audit.repository.AuditLogRepository;
import com.testpilot.common.dto.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/audit-logs")
@Tag(name = "Audit Logs", description = "Project audit trail")
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;

    public AuditLogController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    @PreAuthorize("@projectAccess.canManageProject(principal, #projectId)")
    @Operation(summary = "List audit log entries for a project")
    public ResponseEntity<PageResponse<AuditLogResponse>> listAuditLogs(
            @PathVariable UUID projectId,
            @ParameterObject @PageableDefault(size = 30) Pageable pageable
    ) {
        Page<AuditLogResponse> page = auditLogRepository
                .findByProjectIdOrderByCreatedAtDesc(projectId, pageable)
                .map(log -> new AuditLogResponse(
                        log.getId(),
                        log.getProjectId(),
                        log.getActorId(),
                        log.getAction(),
                        log.getEntityType(),
                        log.getEntityId(),
                        log.getDetailsJson(),
                        log.getRequestId(),
                        log.getCreatedAt()
                ));
        return ResponseEntity.ok(PageResponse.from(page));
    }
}
