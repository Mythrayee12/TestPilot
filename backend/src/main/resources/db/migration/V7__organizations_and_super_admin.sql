-- Multi-tenant Organizations foundation & SUPER_ADMIN role.
CREATE TABLE IF NOT EXISTS organizations (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(150) NOT NULL,
    slug        VARCHAR(80)  NOT NULL UNIQUE,
    status      VARCHAR(24)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_organizations_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

-- Seed the default organization for existing single-tenant records.
INSERT INTO organizations (id, name, slug, status)
VALUES ('00000000-0000-0000-0000-000000000001', 'Default Workspace', 'default', 'ACTIVE')
ON CONFLICT (slug) DO NOTHING;

-- Attach users to an organization (backfilled to Default Workspace).
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS organization_id UUID REFERENCES organizations(id);

UPDATE users
SET organization_id = '00000000-0000-0000-0000-000000000001'
WHERE organization_id IS NULL;

ALTER TABLE users
    ALTER COLUMN organization_id SET NOT NULL,
    ALTER COLUMN organization_id SET DEFAULT '00000000-0000-0000-0000-000000000001';

CREATE INDEX IF NOT EXISTS idx_users_organization_id ON users(organization_id);

-- Attach projects to an organization (backfilled to Default Workspace).
ALTER TABLE projects
    ADD COLUMN IF NOT EXISTS organization_id UUID REFERENCES organizations(id);

UPDATE projects
SET organization_id = '00000000-0000-0000-0000-000000000001'
WHERE organization_id IS NULL;

ALTER TABLE projects
    ALTER COLUMN organization_id SET NOT NULL,
    ALTER COLUMN organization_id SET DEFAULT '00000000-0000-0000-0000-000000000001';

CREATE INDEX IF NOT EXISTS idx_projects_organization_id ON projects(organization_id);

-- Expand role check constraint to allow SUPER_ADMIN, then seed idempotently.
ALTER TABLE roles DROP CONSTRAINT IF EXISTS chk_roles_name;
ALTER TABLE roles ADD CONSTRAINT chk_roles_name
    CHECK (name IN ('SUPER_ADMIN', 'ADMIN', 'QA_ENGINEER', 'DEVELOPER'));

INSERT INTO roles (name, description)
VALUES ('SUPER_ADMIN', 'Platform super administrator with cross-organization tenant management privileges')
ON CONFLICT (name) DO NOTHING;
