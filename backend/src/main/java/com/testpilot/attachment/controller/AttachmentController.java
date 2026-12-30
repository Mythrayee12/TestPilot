package com.testpilot.attachment.controller;

import com.testpilot.attachment.dto.AttachmentResponse;
import com.testpilot.attachment.entity.AttachmentEntityType;
import com.testpilot.attachment.service.AttachmentService;
import com.testpilot.attachment.service.AttachmentService.DownloadPayload;
import com.testpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/attachments")
@Tag(name = "Attachments", description = "Upload, list, download, and delete screenshots, logs, and traces")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Upload an attachment for a test case, execution, or defect (max 10 MB)")
    public ResponseEntity<AttachmentResponse> upload(
            @PathVariable UUID projectId,
            @RequestParam AttachmentEntityType entityType,
            @RequestParam UUID entityId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attachmentService.upload(projectId, entityType, entityId, file, principal));
    }

    @GetMapping
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "List attachments linked to a specific entity")
    public ResponseEntity<List<AttachmentResponse>> list(
            @PathVariable UUID projectId,
            @RequestParam AttachmentEntityType entityType,
            @RequestParam UUID entityId
    ) {
        return ResponseEntity.ok(attachmentService.list(projectId, entityType, entityId));
    }

    @GetMapping("/{attachmentId}/download")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Download an attachment file")
    public ResponseEntity<Resource> download(
            @PathVariable UUID projectId,
            @PathVariable UUID attachmentId
    ) {
        DownloadPayload payload = attachmentService.download(projectId, attachmentId);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(payload.contentType());
        } catch (IllegalArgumentException ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(payload.fileName()).build().toString()
                )
                .body(payload.resource());
    }

    @DeleteMapping("/{attachmentId}")
    @PreAuthorize("@projectAccess.canReadProject(principal, #projectId)")
    @Operation(summary = "Delete an attachment")
    public ResponseEntity<Void> delete(
            @PathVariable UUID projectId,
            @PathVariable UUID attachmentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        attachmentService.delete(projectId, attachmentId, principal);
        return ResponseEntity.noContent().build();
    }
}
