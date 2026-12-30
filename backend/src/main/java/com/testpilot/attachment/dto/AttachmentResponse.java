package com.testpilot.attachment.dto;

import com.testpilot.attachment.entity.AttachmentEntityType;
import java.time.Instant;
import java.util.UUID;

public record AttachmentResponse(
        UUID id,
        UUID projectId,
        AttachmentEntityType entityType,
        UUID entityId,
        String fileName,
        String contentType,
        long sizeBytes,
        UUID uploadedById,
        String uploadedByName,
        Instant createdAt
) {
}
