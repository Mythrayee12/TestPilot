# TestPilot: Intelligent QA Management & Test Execution Platform

TestPilot is a centralized software quality management platform built as a production-style modular monolith using **Java 21, Spring Boot 3, PostgreSQL, Flyway, React, TypeScript, Tailwind CSS, Docker, GitHub Actions, and Playwright**.

---

## Problem Statement

Growing engineering teams often scatter test cases in spreadsheets, execution notes in chat threads, bugs in separate trackers, and automated CI results in ephemeral logs. TestPilot unifies the entire QA lifecycle in one audited, role-secured platform with historical traceability and explainable quality insights.

---

## Features

- **Authentication & Authorization:** Registration, login, inline **6-digit OTP email verification during login** (plus clickable link verification via Mailpit/SMTP), **forgot/reset password flow** (revoking existing refresh tokens on reset), **per-IP auth rate limiting** (`429`), BCrypt(12), short-lived JWT access tokens, SHA-256 refresh token rotation with reuse/replay detection, logout, `ADMIN` / `QA_ENGINEER` / `DEVELOPER` global roles, and project-level RBAC.
- **Project Management:** Create, edit, open, search, filter, archive/restore, and permanently delete projects; manage members and roles; transfer ownership; normalized `project_modules`; atomic sequential key counters (`TP-TC-001`, `TP-DEF-001`); audit logs.
- **Test Case Management:** Ordered steps, expected results, priority & type, search/filter/pagination, duplicate, archive (preserving history), and immutable `JSONB` version snapshots.
- **Test Suite Management:** Create suites, assign team members, add/remove/reorder test cases, archive.
- **Attachments:** Upload, list, download, and delete attachments (screenshots, traces, logs, PDFs, up to 10 MB with allowlisted extensions) on test cases, executions, and defects, persisted in a Docker volume via pluggable `StorageService`.
- **Test Execution:** Create testing cycles, associate suites, record `PASS` / `FAIL` / `BLOCKED` / `SKIPPED` / `NOT_RUN` with actual results, comments, duration, and append-only attempt history linked to exact test case versions. Archived cases cannot be executed.
- **Defect Management:** Report defects from failed/blocked executions or standalone, enforce workflow state transitions, reopen defects (`reopenCount` tracked), assign developers, post comments, and view immutable change history.
- **Analytics & Exports:** Empty-DB safe aggregations, pass/fail percentages, defect severity/status breakdowns, average resolution time, historical cycle trends, and CSV (with formula-injection protection) / JSON exports.
- **Playwright Automation & AI Workflow Generator:** Project-scoped API keys (`X-API-Key`, stored hashed and shown once), idempotent `POST /api/v1/automation/runs` ingestion, **OpenAPI 3.x → `DRAFT` test cases**, **Playwright URL discovery crawler (`e2e/discover.mjs`)**, **AI Prompt → `DRAFT` test cases** (OpenAI-compatible LLM, e.g. Groq / Gemini / OpenAI / Ollama), **AI-generated runnable `.spec.ts` scripts**, and one-click execution inside the isolated **`testpilot-runner`** Playwright container.
- **Multi-Tenant Organizations:** `organizations` workspace table (`V7`), `SUPER_ADMIN` role for cross-tenant management (create / activate / suspend orgs), and `/organizations` UI page.
- **Explainable Quality Insights:** Deterministic rule engine identifying flaky tests (`PASS↔FAIL` flips), repeatedly failing tests, defect hotspot modules, and rising failure rates across cycles.

---

## Architecture

```mermaid
flowchart LR
    UI["React + TS + Tailwind UI"] -->|"REST /api/v1 + Bearer JWT"| API["Spring Boot 3 API"]
    PW["Playwright Test Runner"] -->|"POST /api/v1/automation/runs (X-API-Key)"| API
    API --> SEC["Spring Security (JWT + RBAC + ProjectAccessEvaluator)"]
    SEC --> SVC["Service Layer (Transactions + Optimistic Locking)"]
    SVC --> INS["Quality Insights Engine"]
    SVC --> REPO["Spring Data JPA / Hibernate"]
    REPO --> DB[("PostgreSQL 16 + Flyway")]
    API --> DOC["OpenAPI / Swagger UI"]
```

---

## Database Schema (ER Diagram — 25 Tables, Flyway `V1`–`V7`)

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned_to
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ EMAIL_VERIFICATION_TOKENS : verifies
    USERS ||--o{ PASSWORD_RESET_TOKENS : resets
    USERS ||--o{ PROJECTS : owns
    PROJECTS ||--o{ PROJECT_MEMBERS : has
    USERS ||--o{ PROJECT_MEMBERS : joins
    PROJECTS ||--o{ PROJECT_MODULES : organizes

    PROJECTS ||--o{ TEST_CASES : contains
    PROJECT_MODULES ||--o{ TEST_CASES : groups
    TEST_CASES ||--o{ TEST_STEPS : defines
    TEST_CASES ||--o{ TEST_CASE_VERSIONS : snapshots

    PROJECTS ||--o{ TEST_SUITES : contains
    TEST_SUITES ||--o{ TEST_SUITE_CASES : includes
    TEST_CASES ||--o{ TEST_SUITE_CASES : belongs_to

    PROJECTS ||--o{ TEST_CYCLES : schedules
    TEST_CYCLES ||--o{ TEST_CYCLE_SUITES : runs
    TEST_SUITES ||--o{ TEST_CYCLE_SUITES : linked_to

    TEST_CYCLES ||--o{ TEST_EXECUTIONS : records
    TEST_CASES ||--o{ TEST_EXECUTIONS : tested_by
    TEST_CASE_VERSIONS ||--o{ TEST_EXECUTIONS : snapshots_version
    AUTOMATION_RUNS ||--o{ TEST_EXECUTIONS : produces

    PROJECTS ||--o{ DEFECTS : tracks
    PROJECT_MODULES ||--o{ DEFECTS : categorizes
    TEST_EXECUTIONS ||--o{ DEFECTS : triggers
    DEFECTS ||--o{ DEFECT_COMMENTS : has
    DEFECTS ||--o{ DEFECT_HISTORY : logs

    PROJECTS ||--o{ AUTOMATION_CLIENTS : registers
    AUTOMATION_CLIENTS ||--o{ AUTOMATION_RUNS : submits

    PROJECTS ||--o{ AUDIT_LOGS : audits
    USERS ||--o{ AUDIT_LOGS : performs

    PROJECTS ||--o{ ATTACHMENTS : stores
    USERS ||--o{ ATTACHMENTS : uploads
```

---

## API Overview (`/api/v1`)

Interactive OpenAPI documentation is available at `http://localhost:8080/swagger-ui.html`.

| Module | Base Path | Key Endpoints |
|---|---|---|
| Auth | `/api/v1/auth` | `POST /register`, `/login`, `/verify-login-otp`, `/resend-login-otp`, `/verify-email`, `/resend-verification`, `/forgot-password`, `/reset-password`, `/refresh`, `/logout`, `GET /me` |
| Attachments | `/api/v1/projects/{projectId}/attachments` | `GET /`, `POST /` (multipart), `GET /{attachmentId}/download`, `DELETE /{attachmentId}` |
| Users | `/api/v1/users` | `GET /`, `GET /directory`, `GET /{id}`, `PATCH /{id}/roles`, `PATCH /{id}/status` |
| Projects | `/api/v1/projects` | CRUD + `DELETE /{id}`, `/archive`, `/restore`, `/transfer-ownership`, `/members`, `/modules`, `/audit-logs` |
| Test Cases | `/api/v1/projects/{projectId}/test-cases` | CRUD, `/duplicate`, `/archive`, `/{id}/versions` |
| Test Suites | `/api/v1/projects/{projectId}/test-suites` | CRUD, `/archive`, `/cases`, `/cases/reorder` |
| Execution | `/api/v1/projects/{projectId}/test-cycles` | Cycles CRUD, `/{cycleId}/executions`, `/test-cases/{id}/executions` |
| Defects | `/api/v1/projects/{projectId}/defects` | CRUD, `/{id}/status`, `/{id}/comments`, `/{id}/history` |
| Analytics | `/api/v1/projects/{projectId}/analytics` | `GET /`, `GET /export?format=csv\|json` |
| Insights | `/api/v1/projects/{projectId}/insights` | `GET /` |
| Organizations | `/api/v1/organizations` | `GET /current`, `GET /`, `POST /`, `PATCH /{id}/status` (`SUPER_ADMIN`) |
| Workflow Generator | `/api/v1/projects/{projectId}/test-cases/generate` | `POST /openapi`, `/discovery`, `/ai`, `/ai/playwright-script/{testCaseId}`, `/run-script` |
| Automation | `/api/v1` | `/projects/{id}/automation-clients`, `/projects/{id}/automation-runs`, `POST /automation/runs` (`X-API-Key`) |

---

## Environment Variables

See [`.env.example`](.env.example).

| Variable | Description |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET` | HMAC-SHA256 signing secret (**minimum 32 chars**) |
| `JWT_ACCESS_EXPIRATION_SECONDS` | Access token TTL (default `900`) |
| `JWT_REFRESH_EXPIRATION_SECONDS` | Refresh token TTL (default `604800`) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated frontend origins |
| `BOOTSTRAP_ADMIN_ENABLED` | Set `true` once to seed initial `ADMIN` |
| `BOOTSTRAP_ADMIN_EMAIL` / `_USERNAME` / `_PASSWORD` | Credentials for initial admin (min 12 chars) |
| `MAIL_ENABLED` | Enable SMTP email delivery (default `true` in Docker Compose) |
| `MAIL_REQUIRE_VERIFICATION` | Enforce 6-digit OTP verification during login (default `true` in Compose, `false` in unit/API tests) |
| `MAIL_HOST` / `MAIL_PORT` / `MAIL_UI_PORT` | SMTP host/port and Mailpit web inbox port (default `8025`) |
| `MAIL_FROM` / `FRONTEND_BASE_URL` | Sender address and base URL for verification links |
| `APP_STORAGE_LOCAL_DIR` | Local attachment storage directory (default `/app/uploads`) |
| `LLM_ENABLED`, `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL` | Optional OpenAI-compatible LLM config for AI workflow & script generation (Groq, Gemini, OpenAI, Ollama) |
| `RUNNER_URL` | Internal Playwright runner microservice URL (default `http://runner:4100`) |
| `AUTH_RATE_LIMIT_ENABLED` | Enable per-IP rate limiting on `/api/v1/auth/*` (default `true`) |
| `SERVER_PORT` | Backend host port (`8080` default; set `8081` in `.env` if `8080` is occupied) |

---

## Running with Docker Compose

```bash
cp .env.example .env
# Edit .env with a secure JWT_SECRET
docker compose up -d --build
```

- **Frontend:** `http://localhost:3000` (Dark & Light themes supported)
- **Backend API:** `http://localhost:8080/api/v1` (or `SERVER_PORT` if overridden in `.env`)
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Health:** `http://localhost:8080/actuator/health`
- **Mailpit Inbox (OTP codes & links):** `http://localhost:8025`

To stop (preserving database data):
```bash
docker compose stop
```

---

## Local Development (Without Full Docker Build)

```bash
# 1. Start PostgreSQL
docker compose up -d postgres

# 2. Run Backend
cd backend
export DB_URL=jdbc:postgresql://127.0.0.1:5432/testpilot
export DB_USERNAME=testpilot
export DB_PASSWORD=testpilot_dev_password
export JWT_SECRET=$(openssl rand -hex 32)
export SPRING_PROFILES_ACTIVE=local
./mvnw spring-boot:run

# 3. Run Frontend (new terminal)
cd frontend
npm install
npm run dev
```

---

## Testing Instructions

### Backend Unit & Integration Tests
```bash
# With Docker (Testcontainers PostgreSQL 16)
cd backend && ./mvnw verify

# Without Docker (using local PostgreSQL)
cd backend && TEST_DB_URL=jdbc:postgresql://127.0.0.1:5432/testpilot_test ./mvnw verify -Plocal-pg-it
```

### Frontend Typecheck & Build
```bash
cd frontend
npm install
npm run typecheck
npm run build
```

### Playwright E2E Tests
```bash
cd e2e
npm install
npx playwright install chromium
E2E_BASE_URL=http://localhost:5173 npx playwright test
```

To automatically upload Playwright results tagged with `@PROJECT-TC-001` into TestPilot:
```bash
TESTPILOT_API_URL=http://localhost:8080 \
TESTPILOT_PROJECT_KEY=TP \
TESTPILOT_API_KEY=tp_your_api_key_here \
npx playwright test
```

---

## CI/CD

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every push/PR to `main` and `develop`:
1. **Backend:** Java 21 + `./mvnw -B verify` (unit + Testcontainers PostgreSQL integration tests) + uploads Surefire/Failsafe reports.
2. **Frontend:** Node 22 + `npm run typecheck` + `npm run build`.
3. **E2E:** Boots the full Docker Compose stack, runs Playwright in Chromium, and uploads HTML/JUnit reports.

---

## Screenshots

### Overview Dashboard (Dark & Light Themes)
![Overview Dashboard — Dark Theme](docs/screenshots/dashboard-dark.png)
![Overview Dashboard — Light Theme](docs/screenshots/dashboard-light.png)

### Authentication
![Sign In](docs/screenshots/login.png)

### Projects & Test Cases
![Projects](docs/screenshots/projects.png)
![Test Cases](docs/screenshots/test-cases.png)

### Test Execution, Defects, Analytics & Organizations
![Test Execution](docs/screenshots/executions.png)
![Defects](docs/screenshots/defects.png)
![Analytics & Quality Insights](docs/screenshots/analytics.png)
![Organizations](docs/screenshots/organizations.png)

---

## Future Improvements

- Strict per-organization query scoping across `ProjectAccessEvaluator` & `ProjectService`.
- Optional Google OAuth 2.0 Sign-In (requires a Google Cloud OAuth Client ID).
- Automated TypeScript API client generation from `/v3/api-docs`.
- Webhook/Slack notifications for critical defects and rising failure-rate alerts.
- Project-level `VIEWER` write-restriction refinements and CSV import for bulk test case onboarding.
