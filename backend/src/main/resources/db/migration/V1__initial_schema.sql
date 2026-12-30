-- TestPilot Initial Normalized PostgreSQL Schema (V1)
-- Compatible with PostgreSQL 16, 17, and 18 (uses built-in gen_random_uuid()).

-- =============================================================================
-- 1. Identity & Authorization
-- =============================================================================

CREATE TABLE roles (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(32)  NOT NULL,
    description VARCHAR(255),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_roles_name UNIQUE (name),
    CONSTRAINT chk_roles_name CHECK (name IN ('ADMIN', 'QA_ENGINEER', 'DEVELOPER'))
);

CREATE TABLE users (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL,
    username      VARCHAR(64)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version       BIGINT       NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));
CREATE UNIQUE INDEX uq_users_username_lower ON users (LOWER(username));
CREATE INDEX idx_users_enabled ON users (enabled);

CREATE TABLE user_roles (
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id     UUID        NOT NULL REFERENCES roles (id) ON DELETE RESTRICT,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, role_id)
);

CREATE INDEX idx_user_roles_role_id ON user_roles (role_id);

CREATE TABLE refresh_tokens (
    id                   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id              UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash           VARCHAR(64)  NOT NULL,
    expires_at           TIMESTAMPTZ  NOT NULL,
    revoked_at           TIMESTAMPTZ,
    replaced_by_token_id UUID         REFERENCES refresh_tokens (id) ON DELETE SET NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

-- =============================================================================
-- 2. Projects, Members & Normalized Modules
-- =============================================================================

CREATE TABLE projects (
    id                 UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_key        VARCHAR(16)  NOT NULL,
    name               VARCHAR(150) NOT NULL,
    description        TEXT,
    owner_id           UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    next_case_number   INTEGER      NOT NULL DEFAULT 1,
    next_defect_number INTEGER      NOT NULL DEFAULT 1,
    archived_at        TIMESTAMPTZ,
    archived_by        UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_by         UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_projects_key UNIQUE (project_key),
    CONSTRAINT chk_projects_status CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    CONSTRAINT chk_projects_key_format CHECK (project_key ~ '^[A-Z][A-Z0-9]{1,15}$'),
    CONSTRAINT chk_projects_counters_positive CHECK (next_case_number >= 1 AND next_defect_number >= 1)
);

CREATE INDEX idx_projects_status_owner ON projects (status, owner_id);
CREATE INDEX idx_projects_name_lower ON projects (LOWER(name));

CREATE TABLE project_members (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id   UUID        NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    project_role VARCHAR(32) NOT NULL,
    joined_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_project_members_project_user UNIQUE (project_id, user_id),
    CONSTRAINT chk_project_members_role CHECK (project_role IN ('OWNER', 'QA_LEAD', 'QA_ENGINEER', 'DEVELOPER', 'VIEWER'))
);

CREATE INDEX idx_project_members_user_id ON project_members (user_id);

CREATE TABLE project_modules (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id  UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    name        VARCHAR(100) NOT NULL,
    slug        VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_project_modules_project_slug UNIQUE (project_id, slug)
);

CREATE INDEX idx_project_modules_project_id ON project_modules (project_id);

-- =============================================================================
-- 3. Test Cases, Steps & Immutable Version History
-- =============================================================================

CREATE TABLE test_cases (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID         NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    module_id       UUID         REFERENCES project_modules (id) ON DELETE SET NULL,
    case_key        VARCHAR(40)  NOT NULL,
    title           VARCHAR(255) NOT NULL,
    description     TEXT,
    preconditions   TEXT,
    priority        VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    test_type       VARCHAR(30)  NOT NULL DEFAULT 'FUNCTIONAL',
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    current_version INTEGER      NOT NULL DEFAULT 1,
    created_by      UUID         REFERENCES users (id) ON DELETE SET NULL,
    updated_by      UUID         REFERENCES users (id) ON DELETE SET NULL,
    archived_at     TIMESTAMPTZ,
    archived_by     UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_test_cases_project_key UNIQUE (project_id, case_key),
    CONSTRAINT chk_test_cases_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_test_cases_type CHECK (test_type IN ('FUNCTIONAL', 'REGRESSION', 'SMOKE', 'INTEGRATION', 'E2E', 'SECURITY', 'PERFORMANCE')),
    CONSTRAINT chk_test_cases_status CHECK (status IN ('DRAFT', 'ACTIVE', 'ARCHIVED')),
    CONSTRAINT chk_test_cases_version_positive CHECK (current_version >= 1)
);

CREATE INDEX idx_test_cases_project_status ON test_cases (project_id, status);
CREATE INDEX idx_test_cases_project_priority ON test_cases (project_id, priority);
CREATE INDEX idx_test_cases_module_id ON test_cases (module_id);

CREATE TABLE test_steps (
    id              UUID    PRIMARY KEY DEFAULT gen_random_uuid(),
    test_case_id    UUID    NOT NULL REFERENCES test_cases (id) ON DELETE CASCADE,
    step_number     INTEGER NOT NULL,
    action          TEXT    NOT NULL,
    test_data       TEXT,
    expected_result TEXT    NOT NULL,
    CONSTRAINT uq_test_steps_case_number UNIQUE (test_case_id, step_number),
    CONSTRAINT chk_test_steps_number_positive CHECK (step_number >= 1)
);

CREATE TABLE test_case_versions (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    test_case_id   UUID         NOT NULL REFERENCES test_cases (id) ON DELETE CASCADE,
    version_number INTEGER      NOT NULL,
    snapshot_json  JSONB        NOT NULL,
    change_summary VARCHAR(500),
    created_by     UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_case_versions_case_ver UNIQUE (test_case_id, version_number),
    CONSTRAINT chk_test_case_versions_positive CHECK (version_number >= 1)
);

CREATE INDEX idx_test_case_versions_case_id ON test_case_versions (test_case_id, version_number DESC);

-- =============================================================================
-- 4. Test Suites
-- =============================================================================

CREATE TABLE test_suites (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id  UUID         NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    name        VARCHAR(150) NOT NULL,
    description TEXT,
    assignee_id UUID         REFERENCES users (id) ON DELETE SET NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_by  UUID         REFERENCES users (id) ON DELETE SET NULL,
    archived_at TIMESTAMPTZ,
    archived_by UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_test_suites_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE INDEX idx_test_suites_project_status ON test_suites (project_id, status);
CREATE INDEX idx_test_suites_assignee_id ON test_suites (assignee_id);

CREATE TABLE test_suite_cases (
    id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    suite_id      UUID        NOT NULL REFERENCES test_suites (id) ON DELETE CASCADE,
    test_case_id  UUID        NOT NULL REFERENCES test_cases (id) ON DELETE RESTRICT,
    display_order INTEGER     NOT NULL,
    added_by      UUID        REFERENCES users (id) ON DELETE SET NULL,
    added_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_suite_cases_suite_case UNIQUE (suite_id, test_case_id),
    CONSTRAINT chk_test_suite_cases_order CHECK (display_order >= 0)
);

CREATE INDEX idx_test_suite_cases_suite_order ON test_suite_cases (suite_id, display_order);
CREATE INDEX idx_test_suite_cases_case_id ON test_suite_cases (test_case_id);

-- =============================================================================
-- 5. Test Cycles, Automation Integration & Executions
-- =============================================================================

CREATE TABLE test_cycles (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id  UUID         NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    name        VARCHAR(150) NOT NULL,
    description TEXT,
    environment VARCHAR(80),
    status      VARCHAR(20)  NOT NULL DEFAULT 'PLANNED',
    start_date  DATE,
    end_date    DATE,
    created_by  UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_test_cycles_status CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'ABORTED')),
    CONSTRAINT chk_test_cycles_dates CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date)
);

CREATE INDEX idx_test_cycles_project_status ON test_cycles (project_id, status, start_date DESC);

CREATE TABLE test_cycle_suites (
    cycle_id UUID NOT NULL REFERENCES test_cycles (id) ON DELETE CASCADE,
    suite_id UUID NOT NULL REFERENCES test_suites (id) ON DELETE RESTRICT,
    PRIMARY KEY (cycle_id, suite_id)
);

CREATE TABLE automation_clients (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id     UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    name           VARCHAR(120) NOT NULL,
    api_key_prefix VARCHAR(16)  NOT NULL,
    api_key_hash   VARCHAR(64)  NOT NULL,
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    last_used_at   TIMESTAMPTZ,
    expires_at     TIMESTAMPTZ,
    created_by     UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_automation_clients_key_hash UNIQUE (api_key_hash)
);

CREATE INDEX idx_automation_clients_project_id ON automation_clients (project_id);

CREATE TABLE automation_runs (
    id                   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id           UUID         NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    automation_client_id UUID         NOT NULL REFERENCES automation_clients (id) ON DELETE RESTRICT,
    cycle_id             UUID         REFERENCES test_cycles (id) ON DELETE SET NULL,
    external_run_id      VARCHAR(200) NOT NULL,
    source_framework     VARCHAR(40)  NOT NULL DEFAULT 'PLAYWRIGHT',
    branch               VARCHAR(150),
    commit_sha           VARCHAR(64),
    environment          VARCHAR(80),
    runner_metadata      JSONB,
    total_count          INTEGER      NOT NULL DEFAULT 0,
    passed_count         INTEGER      NOT NULL DEFAULT 0,
    failed_count         INTEGER      NOT NULL DEFAULT 0,
    skipped_count        INTEGER      NOT NULL DEFAULT 0,
    duration_ms          BIGINT       NOT NULL DEFAULT 0,
    received_at          TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_automation_runs_client_external UNIQUE (automation_client_id, external_run_id),
    CONSTRAINT chk_automation_runs_counts CHECK (
        total_count >= 0 AND passed_count >= 0 AND failed_count >= 0
        AND skipped_count >= 0 AND duration_ms >= 0
    )
);

CREATE INDEX idx_automation_runs_project_received ON automation_runs (project_id, received_at DESC);

CREATE TABLE test_executions (
    id                   UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id           UUID        NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    cycle_id             UUID        NOT NULL REFERENCES test_cycles (id) ON DELETE RESTRICT,
    test_case_id         UUID        NOT NULL REFERENCES test_cases (id) ON DELETE RESTRICT,
    test_case_version_id UUID        NOT NULL REFERENCES test_case_versions (id) ON DELETE RESTRICT,
    test_case_version    INTEGER     NOT NULL,
    suite_id             UUID        REFERENCES test_suites (id) ON DELETE SET NULL,
    automation_run_id    UUID        REFERENCES automation_runs (id) ON DELETE SET NULL,
    attempt_number       INTEGER     NOT NULL DEFAULT 1,
    status               VARCHAR(20) NOT NULL,
    actual_result        TEXT,
    comments             TEXT,
    duration_ms          BIGINT,
    executed_by          UUID        REFERENCES users (id) ON DELETE SET NULL,
    executed_at          TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_executions_attempt UNIQUE (cycle_id, test_case_id, attempt_number),
    CONSTRAINT chk_test_executions_status CHECK (status IN ('PASS', 'FAIL', 'BLOCKED', 'SKIPPED', 'NOT_RUN')),
    CONSTRAINT chk_test_executions_attempt_positive CHECK (attempt_number >= 1),
    CONSTRAINT chk_test_executions_duration CHECK (duration_ms IS NULL OR duration_ms >= 0)
);

CREATE INDEX idx_test_executions_project_case_time ON test_executions (project_id, test_case_id, executed_at DESC);
CREATE INDEX idx_test_executions_cycle_status ON test_executions (cycle_id, status);
CREATE INDEX idx_test_executions_automation_run ON test_executions (automation_run_id);

-- =============================================================================
-- 6. Defect Management
-- =============================================================================

CREATE TABLE defects (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID         NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    module_id           UUID         REFERENCES project_modules (id) ON DELETE SET NULL,
    defect_key          VARCHAR(40)  NOT NULL,
    title               VARCHAR(255) NOT NULL,
    description         TEXT         NOT NULL,
    severity            VARCHAR(20)  NOT NULL,
    priority            VARCHAR(20)  NOT NULL,
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN',
    source_execution_id UUID         REFERENCES test_executions (id) ON DELETE SET NULL,
    test_case_id        UUID         REFERENCES test_cases (id) ON DELETE SET NULL,
    reporter_id         UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    assignee_id         UUID         REFERENCES users (id) ON DELETE SET NULL,
    reopen_count        INTEGER      NOT NULL DEFAULT 0,
    resolved_at         TIMESTAMPTZ,
    closed_at           TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_defects_project_key UNIQUE (project_id, defect_key),
    CONSTRAINT chk_defects_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_defects_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_defects_status CHECK (status IN (
        'OPEN', 'IN_PROGRESS', 'BLOCKED', 'RESOLVED', 'VERIFIED',
        'CLOSED', 'REOPENED', 'WONT_FIX', 'DUPLICATE'
    )),
    CONSTRAINT chk_defects_reopen_count CHECK (reopen_count >= 0)
);

CREATE INDEX idx_defects_project_status_severity ON defects (project_id, status, severity);
CREATE INDEX idx_defects_assignee_status ON defects (assignee_id, status);
CREATE INDEX idx_defects_module_id ON defects (module_id);
CREATE INDEX idx_defects_source_execution ON defects (source_execution_id);

CREATE TABLE defect_comments (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    defect_id  UUID        NOT NULL REFERENCES defects (id) ON DELETE CASCADE,
    author_id  UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    body       TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_defect_comments_defect_time ON defect_comments (defect_id, created_at);

CREATE TABLE defect_history (
    id         UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    defect_id  UUID         NOT NULL REFERENCES defects (id) ON DELETE CASCADE,
    changed_by UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    field_name VARCHAR(64)  NOT NULL,
    old_value  TEXT,
    new_value  TEXT,
    reason     VARCHAR(500),
    changed_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_defect_history_defect_time ON defect_history (defect_id, changed_at);

-- =============================================================================
-- 7. Audit Logs
-- =============================================================================

CREATE TABLE audit_logs (
    id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id   UUID         REFERENCES projects (id) ON DELETE SET NULL,
    actor_id     UUID         REFERENCES users (id) ON DELETE SET NULL,
    action       VARCHAR(100) NOT NULL,
    entity_type  VARCHAR(64)  NOT NULL,
    entity_id    VARCHAR(64),
    details_json JSONB,
    request_id   VARCHAR(64),
    ip_address   VARCHAR(64),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_logs_project_time ON audit_logs (project_id, created_at DESC);
CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_logs_actor_time ON audit_logs (actor_id, created_at DESC);
