package com.testpilot.audit.service;

import com.testpilot.audit.entity.AuditLog;
import com.testpilot.audit.repository.AuditLogRepository;
import com.testpilot.common.web.RequestIdFilter;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(
            UUID projectId,
            UUID actorId,
            String action,
            String entityType,
            String entityId,
            Map<String, Object> details
    ) {
        AuditLog log = new AuditLog(
                projectId,
                actorId,
                action,
                entityType,
                entityId,
                details,
                MDC.get(RequestIdFilter.MDC_REQUEST_ID),
                null
        );
        auditLogRepository.save(log);
    }
}
