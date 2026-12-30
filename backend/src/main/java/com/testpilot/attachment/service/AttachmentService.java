package com.testpilot.attachment.service;

import com.testpilot.attachment.dto.AttachmentResponse;
import com.testpilot.attachment.entity.Attachment;
import com.testpilot.attachment.entity.AttachmentEntityType;
import com.testpilot.attachment.repository.AttachmentRepository;
import com.testpilot.audit.service.AuditService;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.project.entity.Project;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.UserRepository;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentService {

    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024; // 10 MB

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "webp", "gif",
            "pdf", "txt", "log", "json", "csv", "har", "zip"
    );

    private final AttachmentRepository attachmentRepository;
    private final ProjectService projectService;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final AuditService auditService;

    public AttachmentService(
            AttachmentRepository attachmentRepository,
            ProjectService projectService,
            UserRepository userRepository,
            StorageService storageService,
            AuditService auditService
    ) {
        this.attachmentRepository = attachmentRepository;
        this.projectService = projectService;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.auditService = auditService;
    }

    @Transactional
    public AttachmentResponse upload(
            UUID projectId,
            AttachmentEntityType entityType,
            UUID entityId,
            MultipartFile file,
            UserPrincipal actor
    ) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("Please choose a non-empty file to upload");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BusinessRuleException("File exceeds maximum allowed size of 10 MB");
        }

        String originalName = sanitizeFileName(file.getOriginalFilename());
        String ext = extensionOf(originalName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessRuleException("Unsupported file type '." + ext + "'. Allowed: PNG, JPG, WebP, GIF, PDF, TXT, LOG, JSON, CSV, HAR, ZIP");
        }

        Project project = projectService.getActiveProjectOrThrow(projectId);
        User uploader = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        String storageKey = projectId + "/" + UUID.randomUUID() + "." + ext;
        String contentType = (file.getContentType() == null || file.getContentType().isBlank())
                ? "application/octet-stream"
                : file.getContentType();

        try {
            storageService.store(storageKey, file.getInputStream());
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read uploaded file", ex);
        }

        Attachment saved;
        try {
            saved = attachmentRepository.save(new Attachment(
                    project, entityType, entityId, originalName, contentType, file.getSize(), storageKey, uploader
            ));
        } catch (RuntimeException ex) {
            storageService.delete(storageKey);
            throw ex;
        }

        auditService.record(
                projectId,
                actor.getId(),
                "ATTACHMENT_UPLOADED",
                entityType.name(),
                entityId.toString(),
                Map.of("fileName", originalName, "sizeBytes", file.getSize())
        );

        return toResponse(saved, uploader.getFullName());
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> list(UUID projectId, AttachmentEntityType entityType, UUID entityId) {
        return attachmentRepository
                .findByProjectIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(projectId, entityType, entityId)
                .stream()
                .map(a -> toResponse(a, a.getUploadedBy().getFullName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public DownloadPayload download(UUID projectId, UUID attachmentId) {
        Attachment attachment = attachmentRepository.findByIdAndProjectId(attachmentId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + attachmentId));
        return new DownloadPayload(
                attachment.getFileName(),
                attachment.getContentType(),
                storageService.load(attachment.getStorageKey())
        );
    }

    @Transactional
    public void delete(UUID projectId, UUID attachmentId, UserPrincipal actor) {
        Attachment attachment = attachmentRepository.findByIdAndProjectId(attachmentId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + attachmentId));
        String storageKey = attachment.getStorageKey();
        String fileName = attachment.getFileName();
        attachmentRepository.delete(attachment);
        storageService.delete(storageKey);

        auditService.record(
                projectId,
                actor.getId(),
                "ATTACHMENT_DELETED",
                attachment.getEntityType().name(),
                attachment.getEntityId().toString(),
                Map.of("fileName", fileName)
        );
    }

    public record DownloadPayload(String fileName, String contentType, Resource resource) {
    }

    private String sanitizeFileName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "attachment.bin";
        }
        String base = raw.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        String name = slash >= 0 ? base.substring(slash + 1) : base;
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private AttachmentResponse toResponse(Attachment a, String uploaderName) {
        return new AttachmentResponse(
                a.getId(),
                a.getProject().getId(),
                a.getEntityType(),
                a.getEntityId(),
                a.getFileName(),
                a.getContentType(),
                a.getSizeBytes(),
                a.getUploadedBy().getId(),
                uploaderName,
                a.getCreatedAt()
        );
    }
}
