-- Metadata table for uploaded attachments (files live on Docker volume / S3 adapter, not as DB blobs).
CREATE TABLE attachments (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id    UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    entity_type   VARCHAR(32)  NOT NULL,
    entity_id     UUID         NOT NULL,
    file_name     VARCHAR(255) NOT NULL,
    content_type  VARCHAR(128) NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    storage_key   VARCHAR(255) NOT NULL,
    uploaded_by   UUID         NOT NULL REFERENCES users (id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_attachments_entity_type CHECK (entity_type IN ('TEST_CASE', 'TEST_EXECUTION', 'DEFECT')),
    CONSTRAINT chk_attachments_size_positive CHECK (size_bytes > 0),
    CONSTRAINT uq_attachments_storage_key UNIQUE (storage_key)
);

CREATE INDEX idx_attachments_lookup ON attachments (project_id, entity_type, entity_id);
CREATE INDEX idx_attachments_uploaded_by ON attachments (uploaded_by);
