package com.testpilot.audit.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID projectId,
        UUID actorId,
        String action,
        String entityType,
        String entityId,
        Map<String, Object> details,
        String requestId,
        Instant createdAt
) {
}
