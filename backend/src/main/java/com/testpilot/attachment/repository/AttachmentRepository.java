package com.testpilot.attachment.repository;

import com.testpilot.attachment.entity.Attachment;
import com.testpilot.attachment.entity.AttachmentEntityType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    @EntityGraph(attributePaths = "uploadedBy")
    List<Attachment> findByProjectIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
            UUID projectId,
            AttachmentEntityType entityType,
            UUID entityId
    );

    Optional<Attachment> findByIdAndProjectId(UUID id, UUID projectId);
}
