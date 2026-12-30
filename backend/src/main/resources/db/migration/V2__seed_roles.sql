-- Seed system roles idempotently.
INSERT INTO roles (name, description)
VALUES
    ('ADMIN', 'Platform administrator with full access to users, projects, and system settings'),
    ('QA_ENGINEER', 'QA engineer who designs test cases, manages suites/cycles, records executions, and reports defects'),
    ('DEVELOPER', 'Developer who reviews test results, investigates failures, and resolves assigned defects')
ON CONFLICT (name) DO NOTHING;
