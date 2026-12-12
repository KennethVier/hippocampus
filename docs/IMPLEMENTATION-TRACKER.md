---
Document ID: IMPLEMENTATION-TRACKER
Title: Hippocampus v1 Detailed Implementation Tracker
Version: 1.0.0
Status: Active
Owner: Project Hippocampus Team
Created: 2026-08-24
Last Updated: 2026-10-04
Purpose: Operational tracker for implementing the frozen Hippocampus v1 Source of Truth phase by phase with concrete build requirements, tests, expected behavior, definition of done, and evidence.
Authority: Document 26 defines implementation order; Documents 00–25 define product/technical requirements; Document 27 governs deviations.
---

# Hippocampus v1 Detailed Implementation Tracker

> **A task is not Done because code exists. It is Done only when the required build exists, the listed validation passes, expected behavior is demonstrated, the Definition of Done is satisfied, and evidence is recorded.**

## Operational Progress Source

This Markdown file is the single live source for implementation task status, blockers, phase outcomes, and completion evidence. Pull requests, commits, CI runs, reviews, and ADRs are evidence referenced here; they are not competing progress sources. `docs/Hippocampus-v1-Implementation-Tracker.xlsx` is a frozen planning/export/reference artifact and is not operational for current status. It is not synchronized with this tracker.

## Status Rules and Task Lifecycle

- **Not Started** — accepted implementation work has not begun. Planning alone does not require a persisted status change.
- **In Progress** — implementation or required validation has begun and remains incomplete across a durable repository state or handoff. Do not create an `In Progress` commit only for ceremony; an atomic Cloud task may move directly from `Not Started` to `Ready for Review` when implementation and all validation available to that environment complete together.
- **Blocked** — a real unresolved dependency, required decision, required external capability, or condition prevents responsible progress. Record what is blocked, the affected validation or Definition of Done item, what is needed, and whether reviewer or ADR action is required. After resolution, clear the current blocker, retain concise resolution history, and return to the justified state: `Not Started`, `In Progress`, or `Ready for Review`. Do not move directly from `Blocked` to `Done` without satisfying completion requirements.
- **Ready for Review** — the intended implementation and tracker build requirements form a complete review candidate; available required validation has actually run; applicable behavior, Definition of Done, authority, architecture, and security assessments are recorded; limitations are explicit; and no known undocumented architecture deviation remains. An implementation agent may declare this state, but it is neither approval nor completion. Review may return the task to `In Progress` or `Blocked` when justified.
- **Done** — applicable final facts establish that the implementation is merged into the reviewed target branch, task-required validation and GitHub Actions checks are green, external implementation review is accepted, expected behavior and Definition of Done are satisfied, final evidence is recorded, current blockers are cleared, limitations are accurate, and any required ADR/document approval is accepted and referenced. An implementation agent must not mark its own work `Done` before required external completion facts exist.

An unavailable tool or service is an **environment limitation**, not automatically a blocker, when responsible implementation can continue and the task can be prepared for authoritative external validation. It becomes a blocker only when it prevents responsible progress or the criteria for the proposed task state. Never turn an environment failure into a pass.

## Evidence Rules

Evidence must be factual and applicable to the owning task. It may include exact local or Cloud validation commands and results, manual behavior verification, PR numbers/links, implementation or merge commit SHAs, workflow run numbers/IDs/links, relevant stable job names and actual conclusions, security/architecture review, accepted ADRs, environment limitations, blockers, and later resolution evidence.

At `Ready for Review`, record implementation completion, available validation results, applicable behavior evidence, factual limitations, scope/authority and security/architecture/ADR assessments, unresolved blockers, and a Definition of Done assessment. Add PR or commit information only once factual; merge evidence is not required merely to enter `Ready for Review`.

At `Done`, additionally record applicable accepted-PR and merge evidence, required GitHub Actions results, external review acceptance, final Definition of Done satisfaction, blocker resolution, and required accepted ADR/document updates. Prefer relevant stable job names such as `backend-quality`, `frontend-quality`, and `security` over a vague "CI passed"; `security-monitoring` is task-specific, not universal.

Do not record speculative "will pass" claims, claim CI passed before it completes, fabricate PRs, URLs, SHAs, or workflow/run IDs, backfill unsupported history, call skipped jobs passed, or suppress required failed/unavailable validation to reach `Done`.

## PR, Review, and Completion Flow

Each implementation PR identifies its tracker task and proposed state, summarizes scope and authorities, reports actual validation and Definition of Done assessment, links factual evidence, assesses security/architecture/ADR impact, and records current blockers. The PR is an evidence and review surface; this file remains the progress source.

Final completion evidence must be committed here after it becomes factual. A small tracker-only completion PR is useful when review acceptance, merge, or required post-merge evidence did not exist during implementation, but it is not mandatory when another already-required, properly scoped update records all final evidence.

A Cloud/environment limitation requires the missing validation in an authoritative environment before `Done`; it does not automatically require post-merge CI. PR CI is sufficient when it validates the complete merge candidate, the task does not require integrated-main evidence, and no merge-only, deployment, or scheduled behavior remains. Post-merge CI is required only for a concrete task, workflow, environment, or phase/release-gate reason.

Begin authority review with the task's `Authority` field and add only sources or accepted ADRs actually implicated. If implementation would change an approved significant architecture, product, or security decision, stop and follow Document 27. A task cannot be `Done` with an undocumented significant deviation.

## Phase Gate Rule

A phase may be marked **PASS** only when:
1. All **Must** tasks in the phase are Done.
2. Where the phase defines an explicit **Gate** task, that task is Done.
3. Required automated suites pass.
4. No undocumented architecture deviation exists.
5. Applicable security/observability requirements introduced in that phase are working.
6. Document 26 phase-completion criteria are satisfied and factual phase evidence is recorded.

Phase outcome is separate from task status. Record it under the phase as **Phase Gate State: Not Evaluated** or **Phase Gate State: PASS**, with **Phase Gate Evidence** supporting `PASS`. Never infer `PASS` merely because code exists. Phase 0 has no explicit Gate task; P0-15 is a Documentation task, not a Phase 0 Gate, and Phase 0 cannot be evaluated as `PASS` until P0-15 is `Done` and the full Phase 0 criteria have been externally verified.


# Phase 0 — Engineering Foundation

**Primary goal:** Reproducible Java/Spring + React foundation with DB, CI, security and architecture tests.

**Milestone:** M0 — Engineering Skeleton

**Implementation items:** 15

**Phase Gate State:** PASS

**Phase Gate Evidence:** External Phase 0 review verdict: **APPROVED FOR PASS**. P0-01 through P0-15 are all Done, and Phase 0 defines no explicit Gate task. The Document 26 Phase 0 exit criteria were externally reviewed and satisfied: backend build, tests, ArchUnit architecture checks, and Flyway migration validation are green; frontend lint, typecheck, tests, and build are green; PostgreSQL 18, pgvector 0.8.6, and pg_trgm 1.6 are verified; Flyway migration from zero and idempotent restart are verified; reusable PostgreSQL/pgvector Testcontainers support has Docker-backed GitHub Actions validation; baseline secret scanning and dependency-review controls are active; and the health, liveness/readiness, structured logging, correlation-ID, and safe-exposure observability foundation is working. Post-merge main quality run #33 (ID 33046936522) succeeded at `8cd9c919bfcbb19345ed8ac56f98b42fd7561229`, with `backend-quality`, `frontend-quality`, and `security` all successful. No undocumented architecture deviation is known. **M0 — Engineering Skeleton is achieved.**


## P0-01 — Create backend repository structure

- **Workstream:** Repository
- **Priority:** Must
- **Status:** Done
- **Goal:** Establish a clean Spring Boot codebase aligned with the modular-monolith architecture.
- **Build:** Create Maven Spring Boot project, Java 25 toolchain, base packages: identity, learning, progress, review, materials, rag, ai, shared, bootstrap.
- **How it works:** Only bootstrap wiring may depend broadly; feature modules must start with explicit boundaries.
- **Dependencies:** None
- **Tests / validation:** mvn test; application context starts; Java 25 verified.
- **Expected result:** Backend starts locally with no architecture violations.
- **Definition of Done:** Build passes, health endpoint responds, repository structure matches Doc 19.
- **Authority:** Documents 17,19,26
- **Evidence / link:** Java 25.0.4; Maven Wrapper 3.9.16; `mvnw.cmd test` and `mvnw.cmd clean verify` passed (1 test, 0 failures); executable JAR `backend/target/hippocampus-backend-0.0.1-SNAPSHOT.jar`; packaged runtime `GET /health` returned 200, `application/json`, and `{"status":"UP"}`; dependency tree and Doc 19 source structure reviewed.
- **Notes / blockers:** _None_

## P0-02 — Create frontend repository structure

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Establish React application baseline.
- **Build:** Create React 19 + TypeScript + Vite project with app, features, components, api, hooks, state, schemas, types, test folders.
- **How it works:** App shell owns providers/router; feature folders own feature UI.
- **Dependencies:** Frontend project
- **Tests / validation:** npm test/build/typecheck/lint.
- **Expected result:** Frontend loads base route without runtime/type errors.
- **Definition of Done:** Build/test/typecheck pass; folders match Doc 20.
- **Authority:** Documents 17,20,26
- **Evidence / link:** Node 24.16.0; npm 11.13.0; React/React DOM 19.2.8, TypeScript 6.0.3, Vite 8.1.5; `npm.cmd test` passed (1 test, 0 failures); typecheck, lint, and production build passed; built preview `GET /` returned 200 HTML with the application root/module entry; direct dependencies and Doc 20 source structure reviewed.
- **Notes / blockers:** _None_

## P0-03 — Configure Spring profiles

- **Workstream:** Backend
- **Priority:** Must
- **Status:** Done
- **Goal:** Separate local/test/pilot configuration safely.
- **Build:** Create application.yml plus local/test/pilot profiles; externalize secrets and resource limits.
- **How it works:** Runtime selects profile; secrets are injected via environment.
- **Dependencies:** Backend project
- **Tests / validation:** Profile-specific smoke tests; no secrets in Git.
- **Expected result:** App boots in local and test profiles with correct overrides.
- **Definition of Done:** Profiles documented and no secret values committed.
- **Authority:** Documents 17,19,22,23
- **Evidence / link:** Java 25.0.4; Maven Wrapper 3.9.16 running on Java 25.0.4; base/local/test/pilot profile configuration and concise backend documentation added; `mvnw.cmd test` and `mvnw.cmd clean verify` passed (4 tests, 0 failures); packaged JAR local `SERVER_PORT` and pilot `PORT` smoke tests returned the exact `/health` contract over HTTP 200; archive contains base/local/pilot configuration and excludes test configuration; secret/later-task configuration scans, dependency/scope audit, and `git diff --check` passed.
- **Notes / blockers:** _None_

## P0-04 — Provision local PostgreSQL + pgvector

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Provide reproducible local relational/vector infrastructure.
- **Build:** Create Docker Compose PostgreSQL 18 with vector and pg_trgm extensions.
- **How it works:** Developers start DB locally; Spring connects through env config.
- **Dependencies:** Backend project
- **Tests / validation:** Container starts; SELECT extversion for vector; pg_trgm enabled.
- **Expected result:** Local DB is reproducible from one command.
- **Definition of Done:** Compose file works and extension tests pass.
- **Authority:** Documents 17,18,23
- **Evidence / link:** Docker 29.5.2 / Docker Desktop 4.75.0 and Docker Compose v5.1.3 verified; `docker compose config` passed; `postgres` service using pinned `pgvector/pgvector:0.8.6-pg18` started healthy; PostgreSQL `18.6` verified; `vector` extversion `0.8.6` and `pg_trgm` extversion `1.6` verified; named persistent volume `hippocampus-postgres-data` exists; stop/start restart kept both extensions enabled; `backend\mvnw.cmd test` passed (4 tests, 0 failures); scope/security audit confirmed no application schema, Flyway, datasource integration, Java persistence code, Maven dependency, pilot/Neon provisioning, or real credentials; `git diff --check` passed.
- **Notes / blockers:** _None_

## P0-05 — Initialize Flyway

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Make schema evolution version-controlled from day one.
- **Build:** Configure Flyway and create baseline migration for extension/bootstrap objects only.
- **How it works:** App startup validates/applies migrations; Hibernate uses validate.
- **Dependencies:** Local PostgreSQL
- **Tests / validation:** Empty DB migration test; second startup is idempotent.
- **Expected result:** Schema builds from zero consistently.
- **Definition of Done:** CI migration-from-zero test passes.
- **Authority:** Documents 17,18,25
- **Evidence / link:** Java 25.0.4; Maven Wrapper 3.9.16 on Java 25.0.4; PostgreSQL 18.6 via local Docker `pgvector/pgvector:0.8.6-pg18`; Docker PostgreSQL healthy on host port 5432 with host/JDBC auth verified for `hippocampus` / `hippocampus`; resolved Flyway/JDBC dependencies: `spring-boot-starter-flyway` 4.1.1, `flyway-database-postgresql` 12.4.0, `postgresql` 42.7.13; fresh temporary DB migration from zero passed; V1 `bootstrap extensions` history successful; second startup idempotency passed; existing P0-04 `hippocampus` DB onboarding passed; `vector` 0.8.6 and `pg_trgm` 1.6 verified; no application/domain tables found; `backend\mvnw.cmd test` passed; `backend\mvnw.cmd clean verify` passed; `backend\mvnw.cmd dependency:tree` reviewed; dependency/scope audit found no JPA, Hibernate config, Spring Data JPA, Testcontainers, Flyway Maven plugin, pilot datasource config, domain schema, indexes, or seed data.
- **Notes / blockers:** P0-05 intentionally does not add Hibernate/JPA configuration. When Hibernate/JPA is introduced by its owning task, schema mutation must remain disabled and Hibernate must validate rather than create/update.

## P0-06 — Add architecture enforcement tests

- **Workstream:** Architecture
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent module drift early.
- **Build:** Configure ArchUnit rules for API→application→domain/ports and infrastructure isolation.
- **How it works:** CI fails if forbidden dependencies appear.
- **Dependencies:** Backend structure
- **Tests / validation:** Introduce deliberate violation test locally, then remove; CI green.
- **Expected result:** Forbidden layer dependencies are automatically detected.
- **Definition of Done:** Architecture tests run on every PR.
- **Authority:** Documents 19,25
- **Evidence / link:** Java 25.0.4; Maven Wrapper 3.9.16 on Java 25.0.4; ArchUnit 1.5.0 test-scoped; eight permanent production-bytecode architecture-rule categories enforce approved module roots, domain independence, application inward dependencies, API-to-application boundaries, feature infrastructure encapsulation, shared independence, bootstrap direction, and top-level module cycle freedom; targeted architecture suite passed (8 tests); temporary negative proofs for domain-to-infrastructure, shared-to-feature, and unapproved root-package placement each failed the targeted Maven test with the expected offending dependency/class, then all fixtures/probes were removed; `backend\\mvnw.cmd test` passed (14 tests); `backend\\mvnw.cmd clean verify` passed (14 tests and executable JAR); `backend\\mvnw.cmd dependency:tree` reviewed; final source/status audit found no temporary fixtures, production placeholders, CI workflow, Spring Modulith, Testcontainers, persistence work, or P0-07 implementation.
- **Notes / blockers:** Architecture tests run in the ordinary Maven test/verify lifecycle. P0-12 owns GitHub Actions workflow integration required to execute them on every PR.

## P0-07 — Create error contract foundation

- **Workstream:** Backend
- **Priority:** Must
- **Status:** Done
- **Goal:** Standardize API failures before features expand.
- **Build:** Implement ProblemDetail/error-code mapper, correlation ID filter, common domain/application exception hierarchy.
- **How it works:** Controllers throw typed errors; central handler maps stable code/message/correlationId.
- **Dependencies:** Backend project
- **Tests / validation:** Controller test for validation, not-found, conflict, internal error.
- **Expected result:** Errors are consistent and do not leak internals.
- **Definition of Done:** Stable error JSON verified.
- **Authority:** Documents 19,22,24
- **Evidence / link:** Java 25.0.4; Maven Wrapper 3.9.16 on Java 25.0.4; Spring Boot-managed `spring-boot-starter-validation` 4.1.1 and `spring-boot-starter-webmvc-test` 4.1.1 resolved; centralized `ProblemDetail` mappings verified for validation 400, application not-found 404, domain conflict 409, typed semantic failure 422, and sanitized internal failure 500; correlation filter verified for caller UUID canonicalization/reuse and generated UUIDs for missing, blank, or invalid values, with matching `X-Correlation-ID` response header and error-body property; validation details expose only field names and generic messages, not rejected values/payloads/binding internals; malformed JSON returns sanitized `MALFORMED_REQUEST` 400 without parser details or content reflection; targeted error-contract suite passed (8 tests); architecture suite passed (8 tests); `backend\\mvnw.cmd test` passed (22 tests); `backend\\mvnw.cmd clean verify` passed (22 tests and executable JAR); dependency/scope audit found no Security, Actuator, MDC/structured logging, JPA, migration, Testcontainers, frontend, or P0-08 implementation.
- **Notes / blockers:** P0-08 owns Actuator, Micrometer, structured logging, and correlation propagation into logs. No unresolved P0-07 blockers.

## P0-08 — Add Actuator and structured logging

- **Workstream:** Observability
- **Priority:** Must
- **Status:** Done
- **Goal:** Make foundation observable immediately.
- **Build:** Enable safe health endpoints, Micrometer baseline, JSON/structured log fields, correlation IDs.
- **How it works:** Every request receives opaque correlation ID propagated to logs.
- **Dependencies:** Backend project
- **Tests / validation:** Health test; log smoke test; sensitive-value grep.
- **Expected result:** Health works and logs contain no secrets.
- **Definition of Done:** Liveness/readiness and correlation verified.
- **Authority:** Documents 17,24
- **Evidence / link:** Java 25.0.4; Maven Wrapper 3.9.16; Spring Boot-managed `spring-boot-starter-actuator` 4.1.1 with built-in Micrometer 1.17.1 meters; temporary `/health` controller removed; general `/actuator/health` and dedicated liveness/readiness groups verified with safe status-limited responses and correct 200/503 availability transitions; Actuator discovery, metrics, sensitive HTTP endpoints, and JMX exposure verified inaccessible; ECS console JSON verified with service name/environment, fluent structured request-completion and unexpected-error events, propagated `correlationId`, safe request path without query, and guaranteed MDC cleanup; synthetic authorization, cookie, query, and body secret markers absent from captured logs and Surefire reports; targeted database-free observability suite passed (10 tests) without an application datasource; existing PostgreSQL-backed Flyway regressions passed with local PostgreSQL healthy; P0-07 error contract and P0-06 architecture rules passed; `backend\mvnw.cmd test` passed (32 tests); `backend\mvnw.cmd clean verify` passed (32 tests and executable JAR); packaged pilot-profile JAR smoke verified expected 200/404 health and exposure behavior with valid ECS JSON; `backend\mvnw.cmd dependency:tree` reviewed with no exporter, APM, tracing, Security, or new persistence dependency; `git diff --check` and final scope audit passed.
- **Notes / blockers:** `/actuator/health` is general application health, not readiness. Deployment probes must use `/actuator/health/liveness` and `/actuator/health/readiness`. Database readiness remains deferred until the owning task introduces the application datasource. No unresolved P0-08 blockers.

## P0-09 — Create application shell and routing

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Provide consistent app frame without feature sprawl.
- **Build:** Implement router, auth-placeholder layout, compact navigation shell, route-level error boundary.
- **How it works:** Feature routes render inside app shell.
- **Dependencies:** Frontend project
- **Tests / validation:** Route smoke tests at desktop/mobile widths.
- **Expected result:** Core routes render and unknown routes fail gracefully.
- **Definition of Done:** Navigation shell works responsively.
- **Authority:** Documents 20
- **Evidence / link:** Node 24.16.0; npm 11.13.0; `react-router` 7.18.2 is the only new direct dependency and `npm.cmd audit --audit-level=high` reported 0 vulnerabilities; app-owned data-router tree implements `/` redirecting to `/home`, all documented static/dynamic route contracts, compact primary navigation, secondary Settings navigation, persistent semantic shell landmarks, sanitized route-level fallback, and safe not-found handling using one generic app-owned placeholder; Vitest/React Testing Library route/navigation suite passed (18 tests) including direct entries, active navigation, shell persistence, route failure, unknown route, and desktop/mobile semantic smoke; headless production-preview visual smoke passed at 1440x900 and 390x844; production preview returned 200 SPA entry HTML for `/`, `/home`, `/subjects/example-subject`, `/missions/example-mission`, and `/unknown-route`; `npm.cmd run typecheck`, `npm.cmd run lint`, and `npm.cmd run build` passed; `npm.cmd ls --depth=0` and source/diff audit confirmed no additional test dependency, P0-10 API client, P0-11 UI system, auth/provider/state/form/Tailwind/Playwright dependency or behavior, speculative feature subtree, backend change, or undocumented architectural deviation; `git diff --check` passed.
- **Notes / blockers:** _None_

## P0-10 — Create centralized API client

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent ad hoc fetch usage.
- **Build:** Implement base URL, credentials, JSON/problem parsing, AbortSignal and multipart helpers.
- **How it works:** All feature API modules depend on this client.
- **Dependencies:** Frontend project
- **Tests / validation:** Unit tests for 2xx, 4xx ProblemDetail, network abort.
- **Expected result:** Errors normalize consistently.
- **Definition of Done:** No direct fetch calls outside approved client/streaming abstraction.
- **Authority:** Documents 20,22
- **Evidence / link:** Node 24.16.0; npm 11.13.0; dependency-free native-fetch client under `frontend/src/api` owns `VITE_API_BASE_URL` validation with same-origin fallback, fixed `credentials: include`, relative backend paths, client-controlled `Accept`/JSON `Content-Type`, blocked caller `Authorization`, JSON/204/multipart handling, caller `AbortSignal`, strict P0-07 ProblemDetail normalization, safe correlation-ID extraction, and normalized request/network/abort/invalid-response failures without raw response/body/parser/network exception or `Error.cause` retention; `.env.example` contains only the public loopback API origin; targeted Vitest API/config suite passed (48 tests) including controlled-header rejection, safe custom headers, browser-owned multipart boundary, invalid deployment configuration, required ProblemDetail fields, correlation precedence, safe fallbacks, aborts, and raw-error non-retention; full Vitest/React Testing Library suite passed (66 tests); `npm.cmd run typecheck`, `npm.cmd run lint`, and `npm.cmd run build` passed; `npm.cmd audit --audit-level=high` reported 0 vulnerabilities; `npm.cmd ls --depth=0` confirmed zero new direct dependencies; production source audit found the sole `fetch` call in `frontend/src/api/apiClient.ts`; secret/browser-storage, package, backend, route, auth, state, retry/cache/timeout, UI, P0-11+, scope, and diff audits passed; required read-only review confirmed header ownership, ApiError sanitization, and scope compliance, and its two minor configuration/test-coverage findings were corrected before final validation; `git diff --check` passed.
- **Notes / blockers:** _None_

## P0-11 — Create core UI states/components

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Standardize basic UX.
- **Build:** Implement Button, Input, Textarea, Select, Card, Dialog/Drawer, Badge, Progress, Skeleton, EmptyState, ErrorState.
- **How it works:** Features compose these without creating a huge UI library.
- **Dependencies:** Frontend project
- **Tests / validation:** Component tests + keyboard/focus smoke tests.
- **Expected result:** Reusable states render consistently.
- **Definition of Done:** Core component suite passes accessibility smoke tests.
- **Authority:** Documents 20,25
- **Evidence / link:** Core UI primitives added under `frontend/src/components/ui` with centralized Contemporary Clinical tokens in `frontend/src/styles/tokens.css`; native semantic Button, Input, Textarea, Select, Card, Dialog, Drawer, Badge, quantitative Progress, decorative Skeleton, EmptyState and safe ErrorState implemented; Dialog/Drawer share the native `<dialog>` lifecycle with test-only JSDOM `showModal`/`close` mocks, native `cancel` handling, accessible title/description associations, initial-focus support, controlled close, backdrop behavior, focus restoration, and a shared explicit sequential Tab/Shift+Tab boundary that wraps eligible descendants and safely focuses the dialog container when none are eligible; the initial Chrome smoke found focus escaping to `body`, the correction was added without replacing native `<dialog>`/`showModal()` behavior, and the focused regression suite plus full Vitest/React Testing Library suite passed (85 tests); `npm.cmd run typecheck`, `npm.cmd run lint`, `npm.cmd run build`, `npm.cmd audit --audit-level=high` (0 vulnerabilities), `npm.cmd ls --depth=0`, and `git diff --check` passed; fresh Chrome smoke rerun passed the three former failures: Dialog desktop Tab/Shift+Tab containment, Drawer desktop Tab/Shift+Tab containment, and Drawer mobile containment at 390x844 with full-width bottom-sheet layout; `@fontsource/hanken-grotesk@5.3.0` remains the only new direct production dependency; source/scope audit confirmed no forbidden UI framework, state/form/schema dependency, feature screen, backend/API change, P0-12 work, or later-task leakage.
- **Notes / blockers:** _None.

## P0-12 — Create GitHub Actions quality pipeline

- **Workstream:** CI/CD
- **Priority:** Must
- **Status:** Done
- **Goal:** Make quality gates automatic.
- **Build:** Add backend tests, frontend lint/typecheck/test, architecture tests, migration integration tests, secret/dependency scans, builds.
- **How it works:** PR must pass deterministic checks before merge.
- **Dependencies:** Repositories
- **Tests / validation:** Open sample PR; intentionally fail one check.
- **Expected result:** CI blocks broken code and reports failures clearly.
- **Definition of Done:** Required jobs green on main.
- **Authority:** Documents 23,25

- **Evidence / link:**
  - GitHub Actions quality workflow implemented in PR #13.
  - Required checks: `backend-quality`, `frontend-quality`, `security`.
  - Initial CI configuration issues corrected:
    - Maven Wrapper executable permission.
    - Dependency Graph enablement.
  - Normal PR run passed all required checks.
  - Intentional CI-gate validation introduced a deterministic failing frontend test; `frontend-quality` failed while `backend-quality` and `security` remained green.
  - Active `main` ruleset prevented merge while the required check failed.
  - Temporary failure was removed and PR returned to green.
  - PR #13 merged to `main`.
  - Post-merge quality run #5 on `main` completed successfully.
  - `backend-quality` passed backend tests, ArchUnit architecture tests, Flyway/PostgreSQL migration integration, and backend build.
  - `frontend-quality` passed lint, typecheck, 85 tests, build, and `npm audit`.
  - `security` passed Gitleaks scanning; Dependency Review remains PR-only and is intentionally skipped on push-to-main runs.
  - No deployment behavior or later-task scope was introduced.

- **Notes / blockers:** _None_

## P0-13 — Add secret scanning and dependency monitoring

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent credential leaks and known vulnerable dependencies.
- **Build:** Configure Gitleaks and Dependabot/security alerts where available; add ignore process documentation.
- **How it works:** Scans run on PR/schedule; findings are triaged.
- **Dependencies:** CI pipeline
- **Tests / validation:** Synthetic fake-secret fixture in isolated test; dependency alert workflow review.
- **Expected result:** Secrets and vulnerable dependency signals are visible before release.
- **Definition of Done:** Security checks documented and active.
- **Authority:** Documents 22,24,25
- **Evidence / link:**
  - P0-13 implementation merged through PR #15 from `feat/p0-13-security-monitoring` into `main`.
  - Added `.github/dependabot.yml` with weekly UTC version-update checks for Maven (`/backend`), npm (`/frontend`), GitHub Actions (`/`), and Docker Compose (`/`); patch/minor Maven, npm, and GitHub Actions updates are grouped per ecosystem, major updates remain individual, open version-update PRs are limited to three per ecosystem, and no dependency update is auto-merged.
  - GitHub recognized the configured Dependabot ecosystems and began performing update checks. Generated Dependabot PRs demonstrated active npm and GitHub Actions monitoring; Maven and Docker Compose recognition/update checks were also verified.
  - Added `.github/workflows/security-monitoring.yml` with Monday 04:17 UTC and manual triggers, `contents: read`, immutable checkout and Gitleaks pins, a runtime-only isolated synthetic-secret detector self-test, redacted output, cleanup, and full fetched-history Gitleaks scanning.
  - The isolated synthetic-secret self-test successfully proved that Gitleaks detects the runtime-generated fixture without committing that fixture to repository history.
  - The first full-history Gitleaks run detected one historical `generic-api-key` finding in `CorrelationIdObservabilityTests.java`.
  - The finding was investigated and confirmed to be a false positive originating from a deliberately synthetic test marker used to verify that sensitive request values are not emitted to logs; it was not an actual credential.
  - The false positive was suppressed using only its exact historical Gitleaks fingerprint in `.gitleaksignore`; no broad path, regex, rule, or commit suppression was introduced.
  - Correction PRs #22 and #23 were merged to `main`, resulting in the exact fingerprint-only suppression and explicit `--gitleaks-ignore-path` use for the full-history scan.
  - Post-remediation manual `security-monitoring` run on `main` completed successfully. Both the isolated detector self-test and full-history Gitleaks scan passed.
  - Existing `backend-quality`, `frontend-quality`, and `security` checks remained active and passed on `main`; backend CI successfully executed the PostgreSQL/Flyway migration integration that had been unavailable in the local environment.
  - Frontend validation passed lint, typecheck, 85 Vitest tests, production build, and `npm audit --audit-level=high` with 0 vulnerabilities.
  - Added `docs/security/DEPENDENCY-AND-SECRET-TRIAGE.md` covering evidence safety, real-secret rotation, false-positive and fingerprint-only suppression, historical findings, dependency severity/classification, scheduled-failure response, external settings, and completion evidence.
  - No `.gitleaks.toml`, broad Gitleaks suppression, committed secret-shaped fixture, auto-merge behavior, OWASP/NVD scanner, application dependency, service, repository secret, application-code change, database change, or later-task scope was introduced; the existing `.github/workflows/quality.yml` required jobs and behavior remain unchanged.
  - Applicable GitHub repository security settings, including Dependabot alerts/security updates were reviewed and verified active.

- **Notes / blockers:** _None_

## P0-14 — Create Testcontainers foundation

- **Workstream:** Testing
- **Priority:** Must
- **Status:** Done
- **Goal:** Provide realistic integration tests.
- **Build:** Configure PostgreSQL 18 + pgvector Testcontainer base test support.
- **How it works:** Integration tests create isolated DB and run Flyway.
- **Dependencies:** Backend + Docker
- **Tests / validation:** Repository smoke test against container.
- **Expected result:** CI can test actual PostgreSQL behavior.
- **Definition of Done:** Reusable integration test base committed.
- **Authority:** Documents 17,25
- **Evidence / link:** Added Spring Boot-managed `org.testcontainers:testcontainers-postgresql` test dependency, resolved at Testcontainers 2.0.5 with `testcontainers-jdbc`, `testcontainers-database-commons`, and core `testcontainers` transitively; created reusable test-source-only `PostgresIntegrationTestSupport` using the Testcontainers 2.x `org.testcontainers.postgresql.PostgreSQLContainer` API and pinned `pgvector/pgvector:0.8.6-pg18` image without an artificial compatible-substitute declaration or fixed host-port binding; migrated the Flyway smoke test from localhost/manual Compose database administration to an initially empty ephemeral container and container-provided JDBC URL, credentials, host, and mapped port; assertions cover the dynamic endpoint, queried PostgreSQL major version 18, successful V1 history, `vector` 0.8.6, `pg_trgm` 1.6, zero failed migrations, no domain tables, and second-startup idempotency; removed the redundant `backend-quality` PostgreSQL service and `HIPPOCAMPUS_POSTGRES_PORT` while preserving `./mvnw -B -ntp clean verify`. Codex Cloud validation: `mvn -B -ntp dependency:tree -Dincludes=org.testcontainers` passed; `mvn -B -ntp -DskipTests test-compile` passed; `mvn -B -ntp -Dtest='!FlywayMigrationApplicationTests' test` passed all 30 non-container backend tests, including 8 ArchUnit tests; `docker version` could not run because the Docker CLI/daemon is unavailable; `mvn -B -ntp -Dtest=FlywayMigrationApplicationTests test`, `mvn -B -ntp test`, and `mvn -B -ntp clean verify` each failed at the unskipped Testcontainers test because no Docker environment or `/var/run/docker.sock` was available. GitHub Actions has not been executed for this implementation.
  - PR #25 merged with implementation head `df972fcd3f3aad6ef8d602cffad327bb43c76886` and merge commit `b637e1c6755916196a79906ac5afe80f205e9393`.
  - PR quality run #26 (run ID `33021748944`) succeeded; `backend-quality`, `frontend-quality`, and `security` all succeeded. The backend job supplied the required Docker/Testcontainers-backed validation.
  - Post-merge main quality run #27 (run ID `33022026985`) succeeded at `b637e1c6755916196a79906ac5afe80f205e9393`; all required jobs succeeded on `main`.
  - P0-14 Definition of Done is satisfied.
- **Notes / blockers:** _None_

## P0-15 — Create implementation tracker process

- **Workstream:** Documentation
- **Priority:** Must
- **Status:** Done
- **Goal:** Make completion evidence mandatory.
- **Build:** Add tracker workflow, statuses, phase-gate rules, authority references, evidence links.
- **How it works:** Task may only move to Done when DoD and tests pass.
- **Dependencies:** Docs frozen
- **Tests / validation:** Review tracker with Phase 0 tasks.
- **Expected result:** Implementation work has a single progress source.
- **Definition of Done:** Tracker committed and used in PR workflow.
- **Authority:** Documents 26,27
- **Evidence / link:** Added the canonical Markdown tracker lifecycle, factual evidence policy, blocker/environment-limitation distinction, PR/review/completion flow, authority/ADR rule, separate phase-level PASS convention, and Phase 0 Gate clarification; declared the XLSX a frozen non-operational planning/export/reference artifact; created a lightweight PR template; updated the documentation handoff; audited P0-01 through P0-14 and removed only the stale `commit/PR pending` suffixes from P0-01 through P0-04. Documentation validation and scope audit passed; `git diff --check` passed. ADR assessment: no ADR required because this implements Documents 26 and 27 without changing approved architecture, product, or security decisions.
  - External implementation review approved P0-15 and PR #27, with implementation head `5f09eb44ad211db177e281df60e9fbfc8916bc7e`.
  - PR quality run #30 (run ID `33038116024`) succeeded; `backend-quality`, `frontend-quality`, and `security` all succeeded.
  - PR #27 merged successfully; merge commit `3e4408e8ab89f5772896dd732e781e4149275c1d` is the reviewed `main` commit.
  - `.github/PULL_REQUEST_TEMPLATE.md` is present on `main`. PR #27 used the tracker-oriented fields, and this follow-up completion PR uses the same tracker-oriented workflow after the template reached `main`; the tracker-oriented PR workflow is operational.
  - The P0-15 Expected Result is satisfied: implementation work has one operational progress source. The Definition of Done is satisfied: the tracker is committed and used in PR workflow. ADR not required. Current blockers: none.
- **Notes / blockers:** _None_

# Phase 1 — Identity + Core Student Workspace

**Primary goal:** Secure private student identity, session lifecycle and ownership boundary.

**Implementation items:** 11

**Phase Gate State:** PASS

**Phase Gate Evidence:** External Phase 1 implementation/security review accepted P1-11 and found no blocking Critical, High, or Medium finding in the changed gate surface. P1-01 through P1-11 are Done. PR [#63](https://github.com/KennethVier/hippocampus/pull/63) implemented the Phase 1 end-to-end gate and was merged into `main` as `e2ca5da0a290c8a8299a257b01b86dd5e3d98acc`. PR quality run #120 (ID `33301280849`) succeeded with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` all successful. Its non-skipped real Playwright journey provisioned two isolated PostgreSQL students and passed the shared-browser User A → logout → User B authoritative-session isolation flow. The PR `security` job completed explicit commit-range secret scanning and dependency review successfully. Post-merge `main` quality run #121 (ID `33301405280`) also succeeded at the merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` successful; the dependency-review step was skipped for that `push` run and is not counted as passed. Authentication, server-side session lifecycle, current-user authority, CSRF, CORS, frontend protected-route/session recovery, private client-state clearing, and reusable ownership/IDOR isolation have authoritative Phase 1 validation. Document 26 Phase 1 exit criteria are satisfied: a student can authenticate and securely enter a private Hippocampus workspace, and cross-user access tests pass. No undocumented architecture deviation or current Phase 1 blocker is known.


## P1-01 — Create user schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist internal user identity.
- **Build:** Create users table/entity/repository with UUID, email, display_name, status, timestamps.
- **How it works:** Internal user ID is ownership root; provider/session details remain separate.
- **Dependencies:** P0 Flyway
- **Tests / validation:** Migration/repository CRUD/unique-email tests.
- **Expected result:** Users persist and unique constraints hold.
- **Definition of Done:** Migration + entity mapping + repository tests pass.
- **Authority:** Documents 18
- **Evidence / link:** Implementation PR [#32](https://github.com/KennethVier/hippocampus/pull/32) merged into `main` at merge commit `e620f9e28ac54e3f6bdb7f8661014179af81de74`. PR quality run #42 (`33095461285`) succeeded, including backend `./mvnw -B -ntp clean verify`, PostgreSQL/Testcontainers migration and repository validation, and 35 backend tests with zero failures, errors, or skips. Post-merge `main` quality run #43 (`33095906351`) succeeded at the merge commit.
- **Notes / blockers:** None.

## P1-02 — Implement authentication flow

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Allow a student to establish an authenticated session.
- **Build:** Implement chosen v1 login credential flow using Spring Security; map identity to users.id.
- **How it works:** Successful authentication creates/uses server-side session.
- **Dependencies:** User schema
- **Tests / validation:** Auth integration tests: valid/invalid/disabled user.
- **Expected result:** Authenticated user can enter app; invalid credentials reveal no sensitive details.
- **Definition of Done:** Auth tests pass and flow documented.
- **Authority:** Documents 22
- **Evidence / link:** PR #37 merged at f38da0394896b500b7d2dbc595ea165c559c2fb6; post-merge `quality` workflow run #55 (run ID 33144274234) on `main` succeeded with `backend-quality`, `frontend-quality`, and `security`; external implementation review accepted; V3 credential migration and Hibernate mapping; Spring Security JSON login with exact-email database authentication, generic credential failures, server-side context persistence/session rotation, and bounded fixed-window throttling; provider unit, PostgreSQL credential-repository, end-to-end authentication integration, deterministic limiter, migration-contract, and authentication-flow documentation coverage.
- **Notes / blockers:** _None_

## P1-03 — Configure Spring Session JDBC

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist sessions server-side.
- **Build:** Enable Spring Session JDBC and required schema; configure idle timeout.
- **How it works:** Browser stores only secure session cookie.
- **Dependencies:** Authentication flow
- **Tests / validation:** Session persistence/expiry/restart tests.
- **Expected result:** Session survives app restart if DB remains; expired sessions fail.
- **Definition of Done:** Session tests pass.
- **Authority:** Documents 17,22
- **Evidence / link:** Boot-managed `spring-boot-starter-session-jdbc` (Spring Session 4.1.1) is configured with Flyway V4's standard PostgreSQL Spring Session schema, a configurable 30-minute idle timeout, and profile-scoped cookie policy (local/test HttpOnly + SameSite=Lax + Path=/api; pilot Secure + SameSite=None). Testcontainers-backed real-server integration tests prove authenticated session persistence, session-ID rotation, database-backed restart survival, and deterministic expiry rejection; migration tests assert tables, indexes, and cascade foreign key; profile tests assert cookie settings. Focused validation (`AuthenticationFlowIntegrationTests,SpringSessionJdbcIntegrationTests,CsrfProtectionIntegrationTests`) passed with 17 tests and zero failures/errors/skips; full backend `clean verify` passed with 63 tests and zero failures/errors/skips. Authentication-flow documentation updated in `docs/security/authentication-flow.md`.
- **Notes / blockers:** _None_

## P1-04 — Implement CSRF protection

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Protect cookie-authenticated mutations.
- **Build:** Configure Spring Security CSRF and frontend token acquisition/submission.
- **How it works:** GETs read; state-changing requests require valid CSRF token.
- **Dependencies:** Auth/session
- **Tests / validation:** Missing-token rejection and valid-token success tests.
- **Expected result:** Cross-site forged state change is rejected.
- **Definition of Done:** CSRF tests pass.
- **Authority:** Documents 22,25
- **Evidence / link:** Spring Security uses an explicit `HttpSessionCsrfTokenRepository` with the `X-CSRF-TOKEN` header, session-bound tokens, XOR masking, and CSRF-aware authentication-session strategy; `GET /api/auth/csrf` acquires the token for the frontend, while the frontend acquires and submits it immediately before every non-safe request and uses `credentials: include`. Integration coverage proves login/session-ID rotation, pre-login token invalidation, fresh post-login token success, missing/invalid token rejection, session binding, and preservation of the generic `ACCESS_DENIED` contract for non-CSRF denials. Focused backend validation (`AuthenticationFlowIntegrationTests,SpringSessionJdbcIntegrationTests,CsrfProtectionIntegrationTests`) passed with 17 tests and zero failures/errors/skips; full backend `clean verify` passed with 63 tests and zero failures/errors/skips. Existing frontend validation remains 46 focused tests and 103 full-suite tests, with typecheck, lint, and build passing. No CORS, JWT, Redis, migration, or later-phase changes were introduced.
- **Notes / blockers:** _None_

## P1-05 — Restrict CORS

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Allow only approved origins.
- **Build:** Configure local and pilot frontend origins with credentials support.
- **How it works:** Backend rejects credentialed requests from unapproved origins.
- **Dependencies:** Profiles
- **Tests / validation:** CORS integration tests.
- **Expected result:** Approved frontend works; wildcard credentialed CORS absent.
- **Definition of Done:** CORS tests pass.
- **Authority:** Documents 22
- **Evidence / link:** PR [#47](https://github.com/KennethVier/hippocampus/pull/47) was externally approved and merged into `main` at merge commit `6b1b7b860d46f0aac30c8fb3ec9ae4cbed417ad8`. PR quality run #77 (`33231440671`) completed successfully with `backend-quality`, `frontend-quality`, and `security` all successful. CORS integration coverage proves exact approved credentialed origins succeed; unapproved origins and disallowed methods receive no credentialed CORS access; wildcard/pattern origins are rejected by typed configuration; same-origin requests remain unaffected; local/test/pilot profiles bind the intended origin policy. Spring Security authentication, Spring Session JDBC, CSRF, backend authorization/ownership, and secure pilot cookie requirements remain unchanged. No dependency, migration, JWT, Redis, P1-06+, or architecture deviation was introduced. Independent OWASP-oriented review found no blocking issue; no ADR was required; the expected result and Definition of Done are satisfied.
- **Notes / blockers:** _None_

## P1-06 — Create current-user access abstraction

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Remove client-controlled ownership identity.
- **Build:** Implement CurrentUser/AuthenticatedUser port resolved from Spring Security principal.
- **How it works:** Application use cases obtain user ID server-side.
- **Dependencies:** Authentication
- **Tests / validation:** Unit/integration tests; attempts to inject userId ignored/rejected.
- **Expected result:** Resource ownership always derives from session.
- **Definition of Done:** No use case accepts client userId as authority.
- **Authority:** Documents 19,22
- **Evidence / link:** PR [#49](https://github.com/KennethVier/hippocampus/pull/49) was externally approved and merged into `main` at merge commit `ed690f925623e0bbb82d4393665ff4a56413d2a2`. PR quality run #81 (`33233085385`) completed successfully with `backend-quality`, `frontend-quality`, and `security` all successful. The implementation adds a privacy-minimal immutable `AuthenticatedUser` record, a framework-independent `CurrentUser` port, and a `SpringSecurityCurrentUser` infrastructure adapter that derives the persisted `users.id` exclusively from the trusted authenticated `HippocampusPrincipal`; missing, unauthenticated, or unexpected principals fail closed. Focused unit and Spring Security integration coverage proves trusted-principal resolution, unauthenticated denial, unexpected-principal rejection, and that a client-supplied `userId` cannot override the session-derived ownership identity. No `/me`, logout UX, roles, JWT, dependency, schema, configuration, or P1-07+ behavior was introduced. General implementation review verdict was **APPROVED** and the independent OWASP-oriented review verdict was **SECURITY PASS** for the P1-06 changed surface; no ADR was required; the expected result and Definition of Done are satisfied.
- **Notes / blockers:** _None_

## P1-07 — Implement /me session endpoint

- **Workstream:** Backend
- **Priority:** Should
- **Status:** Done
- **Goal:** Give frontend safe session/user context.
- **Build:** Return minimal user profile/session state.
- **How it works:** Frontend queries /me on authenticated shell bootstrap.
- **Dependencies:** Current-user abstraction
- **Tests / validation:** API tests authenticated/unauthenticated.
- **Expected result:** Frontend can determine logged-in user without tokens.
- **Definition of Done:** Endpoint stable and privacy-minimal.
- **Authority:** Documents 20,22
- **Evidence / link:** PR [#51](https://github.com/KennethVier/hippocampus/pull/51) was accepted and merged into `main`. `GET /api/auth/me` is implemented using the existing `CurrentUser` abstraction, which derives identity from the authenticated server principal, and returns only `{ "userId": "<uuid>" }`. The authenticated API test passes; an unauthenticated request returns `AUTHENTICATION_REQUIRED`. The response exposes no email, token, session ID, credentials, roles, or unrelated profile data. No frontend P1-08 work, security configuration, schema, dependency, JWT, or bearer-token changes were introduced. GitHub Actions quality validation passed for the P1-07 PR head; the expected result and Definition of Done are satisfied.
- **Notes / blockers:** _None_

## P1-08 — Implement login/session recovery UX

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Handle auth lifecycle cleanly.
- **Build:** Create login screen, protected routes, session bootstrap, expired-session redirect, return-path handling.
- **How it works:** TanStack Query tracks /me; no tokens in localStorage.
- **Dependencies:** Auth API
- **Tests / validation:** RTL/Playwright login/logout/expiry tests.
- **Expected result:** User logs in/out; expired session returns safely to login.
- **Definition of Done:** Critical E2E auth journey passes.
- **Authority:** Documents 20,25
- **Evidence / link:** PR [#56](https://github.com/KennethVier/hippocampus/pull/56) was externally reviewed and merged into `main` as `8e1f27def3ddd43d158c11421eafd26badcd5732`. The reviewed head `20dd40cbdc2908e4cb6bad9cf62b895eb78b615e` implements the browser session lifecycle with a public accessible login page, TanStack Query-owned `GET /api/auth/me` bootstrap, protected routes that withhold private content until authentication is known, strict same-application return-path validation, expired-session recovery, and framework-native CSRF-protected `POST /api/auth/logout`; no authentication token or session identifier is stored in browser storage. Final PR quality run #99 (ID `33259301437`) completed successfully with `backend-quality`, `frontend-quality`, `auth-e2e`, and `security` all successful. The non-skipped `auth-e2e` job ran the real PostgreSQL-backed Spring backend and browser flow using an isolated runtime-provisioned account and proved invalid-login handling, successful login with protected-route restoration, server-session invalidation and safe reauthentication, real logout followed by `401 AUTHENTICATION_REQUIRED` from `/api/auth/me`, and absence of auth state in local/session storage. General implementation review: **APPROVED** after accessibility, logout-contract, and E2E evidence findings were remediated. Independent adversarial review: **SECURITY PASS** for the P1-08 changed surface after CI Playwright trace retention was disabled to avoid retaining authentication trace data. No ADR was required because the approved opaque server-session architecture remains unchanged. P1-09 generalized private-state clearing remains deferred and was not implemented. The expected result and critical E2E Definition of Done are satisfied.
- **Notes / blockers:** _None_

## P1-09 — Clear private state on logout

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent shared-device leakage.
- **Build:** Clear query cache, user-scoped Zustand, active streams and drafts on logout.
- **How it works:** Logout response invalidates backend session then frontend state.
- **Dependencies:** Frontend auth
- **Tests / validation:** Component/E2E shared-device test.
- **Expected result:** Next user cannot see previous user's cached data.
- **Definition of Done:** Logout privacy test passes.
- **Authority:** Documents 20,22
- **Evidence / link:** Added a narrow frontend private-state lifecycle that awaits cancellation of every active TanStack query and clears the complete shared QueryClient, including QueryCache and MutationCache, only after the existing CSRF-protected backend logout succeeds; authoritative `401 AUTHENTICATION_REQUIRED` session expiry uses a single-shot transition that withholds private content, performs the same cleanup exactly once, preserves the safe structured return state, and replace-navigates to login. Focused Vitest/RTL validation passed with 12 tests covering multi-key User A query removal, mutation-state removal, AbortSignal cancellation, late-result non-repopulation, backend-success-before-cleanup ordering, network/5xx/401/403 logout failure preservation, exact-once expiry cleanup, and same-QueryClient/runtime User A-to-User B observable isolation; the full frontend suite passed with 129 tests, and typecheck, lint, build, and `git diff --check` passed. General implementation review verdict: **APPROVED** after two test-evidence gaps were remediated. Independent adversarial review verdict: **SECURITY PASS** for the P1-09 changed surface, with the scoped caveat that TanStack Query has no generic active-mutation cancellation API and no current private active product mutation exists. Repository audits confirmed no current Zustand store/dependency, SSE/EventSource owner, global or persisted draft owner, or application-owned private browser persistence, so no fake owners or speculative cleanup infrastructure were added. No dependency, backend, schema, migration, API, CI, ADR, browser-storage, or P1-10+ change was introduced. Implementation PR [#59](https://github.com/KennethVier/hippocampus/pull/59) was externally reviewed and merged into `main` as `a6dd08e0dc781359d33349d4f161c6e9773b159a`. Post-merge main quality workflow run #110 (ID `33261934158`) succeeded at that merge commit, with `frontend-quality`, `backend-quality`, `security`, and `auth-e2e` all successful. The real authentication E2E journey passed in GitHub Actions, resolving the implementation-time local limitation caused by unavailable runtime-provisioned E2E credentials. The expected result and Definition of Done are satisfied, with no current blockers.
- **Notes / blockers:** _None_

## P1-10 — Add ownership authorization test harness

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Make IDOR checks reusable for every future resource.
- **Build:** Create test helpers with User A/User B and assertion patterns for 403/404/no data.
- **How it works:** Every new user-owned API reuses harness.
- **Dependencies:** Auth
- **Tests / validation:** Harness self-test.
- **Expected result:** Cross-user tests become cheap and mandatory.
- **Definition of Done:** Harness self-test passes and reuse contract is established for subsequent user-owned resource tests.
- **Authority:** Documents 22,25
- **Evidence / link:** Added the reusable P1-10 ownership/IDOR authorization test harness under "com.hippocampus.testing.security", including "OwnershipTestUser", "OwnershipTestUsers", "OwnershipTestRequests", "OwnershipAssertions", and "OwnershipAuthorizationHarnessTests". The harness establishes deterministic persisted User A/User B identities, authenticated request helpers, exact 403/404 ownership-policy assertions, foreign protected-data leakage checks across response bodies and headers, collection isolation checks, and denied-mutation state preservation with subsequent owner mutation success. The testing/security skill now directs future user-owned backend API tests to reuse "OwnershipTestUsers", "OwnershipTestRequests", and "OwnershipAssertions" rather than recreate ad-hoc ownership fixtures. PR #61 ("3fc94e674dfc57652a75e7059b6f050f284af274") passed GitHub Actions quality run #115 (ID "33298484212"): "backend-quality", "frontend-quality", "security", and "auth-e2e" all succeeded. "backend-quality" completed the backend tests, architecture tests, migrations, and build successfully. External implementation and security-harness review accepted P1-10 after the ownership harness and no-data-leak contract were verified. Implementation PR [#61](https://github.com/KennethVier/hippocampus/pull/61) was merged into `main` as `82bc5398bb0c2bf74569a3b0250fbe8e4b500e32`. Post-merge main quality run #117 (ID `33298854808`) succeeded at the merge commit, with `backend-quality`, `frontend-quality`, `security`, and `auth-e2e` all successful. The reusable ownership harness self-test and reuse contract, expected result, and Definition of Done are satisfied, with no current blockers. No production authorization behavior, P1-11 implementation, or Phase 2 scope was introduced.
- **Notes / blockers:** _None_

## P1-11 — Phase 1 end-to-end gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove private student workspace exists.
- **Build:** Run auth, session, CSRF, CORS, ownership and frontend journey as one release gate.
- **How it works:** All Phase 1 pieces operate together.
- **Dependencies:** All P1 tasks
- **Tests / validation:** Playwright + backend security suite.
- **Expected result:** Student securely enters and exits private workspace.
- **Definition of Done:** All Phase 1 acceptance tests green; no cross-user leak.
- **Authority:** Documents 26
- **Evidence / link:** P1-11 strengthens the existing real Playwright authentication journey into one shared-browser User A to User B acceptance flow. GitHub Actions provisions two distinct runtime-only PostgreSQL students with independently generated passwords and accepted password hashes; the browser verifies each server-authoritative `/api/auth/me` identity, logout invalidation, distinct user IDs, empty browser authentication storage, and safe expiry behavior. The existing backend Phase 1 security suite and P1-10 `OwnershipAuthorizationHarnessTests` remain unchanged and authoritative, while a lightweight fail-closed `phase1-gate` aggregates `backend-quality`, `frontend-quality`, `auth-e2e`, and `security` without duplicating their workloads. Local frontend validation passed with 129 tests, typecheck, lint, and production build; local backend and real-browser execution were unavailable in the implementation workspace and were subsequently resolved by authoritative GitHub Actions. External implementation/security review accepted P1-11 with no blocking Critical, High, or Medium finding, no architecture deviation, no production security weakening, and no Phase 2 scope leakage; ADR not required. Implementation PR [#63](https://github.com/KennethVier/hippocampus/pull/63), head `c122efb1021e488359fe72cb37e7b1e7c0a76a8e`, merged into `main` as `e2ca5da0a290c8a8299a257b01b86dd5e3d98acc`. PR quality run #120 (ID `33301280849`) and post-merge quality run #121 (ID `33301405280`) both succeeded with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` successful. The real two-user Playwright journey executed without being skipped and passed (`1 passed`), proving the shared-browser User A → logout → User B authoritative-session isolation flow. PR run #120 completed explicit commit-range secret scanning and dependency review successfully; the post-merge `push` run's skipped dependency-review step is not counted as passed. The Expected Result and Definition of Done are satisfied, with no current blockers.
- **Notes / blockers:** _None_

# Phase 2 — Subjects + Topics + Learning Materials

**Primary goal:** Students can organize subjects/topics and privately upload/manage learning materials.

**Implementation items:** 13

**Phase Gate State:** PASS

**Phase Gate Evidence:** P2-01 through P2-13 are Done. The explicit Phase 2 gate was implemented in PR [#94](https://github.com/KennethVier/hippocampus/pull/94): the PostgreSQL-backed integration gate composes Subject/Topic creation, upload/storage/persistence, the owner-scoped MaterialTopicLink application boundary, cross-user denial, logical deletion, and deleted-Material fail-closed behavior; the real Playwright journey proves the corresponding student-facing private organization/upload/delete lifecycle. Exact-final-head PR quality run [#227](https://github.com/KennethVier/hippocampus/actions/runs/33596931476) (ID `33596931476`) succeeded with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` all successful, and its PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. External general implementation review verdict is **APPROVED** (PR comment ID `5505109346`) and independent adversarial security review verdict is **SECURITY PASS** (PR comment ID `5505113377`), with no unresolved blocking Critical, High, or Medium finding. PR #94 merged into `main` as `a58e48251fefb6a74d635089296a883c9c10418c`. Post-merge `main` quality run [#228](https://github.com/KennethVier/hippocampus/actions/runs/33603700687) (ID `33603700687`) succeeded on that exact merge commit with all six jobs successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #227. Document 26 Phase 2 exit criteria are satisfied: a student can privately organize subjects, topics, and uploaded medical learning materials. Applicable Phase 2 security/observability requirements are working, no undocumented architecture deviation is known, and no current Phase 2 blocker remains.


## P2-01 — Create subject/topic/subtopic schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist learner organization.
- **Build:** Create Subject, Topic, and Subtopic tables/entities/repos with the Subject → User, Topic → Subject → User, and Subtopic → Topic → Subject → User ownership hierarchy and an `ACTIVE` / `ARCHIVED` lifecycle state on all three entities.
- **How it works:** Subject belongs to user; Topic belongs to Subject; one explicit Subtopic level.
- **Dependencies:** P1 identity
- **Tests / validation:** Flyway, FK, uniqueness, ownership repository tests.
- **Expected result:** Organization persists with correct hierarchy.
- **Definition of Done:** Schema and CRUD tests pass.
- **Authority:** Documents 18
- **Evidence / link:** Added Flyway `V5__create_learning_organization.sql` with normalized `users → subjects → topics → subtopics` ownership, non-cascading `ON DELETE RESTRICT` foreign keys, constrained `ACTIVE` / `ARCHIVED` status on all three tables, the per-user case-insensitive Subject-name functional unique index, and Topic/Subtopic parent indexes; the Subject unique index also serves the owner-prefix lookup without a redundant `subjects(user_id)` index. Added the shared `LearningOrganizationStatus` persistence enum, UUID/`Instant` JPA entities with lazy unidirectional intra-aggregate parent relationships and no cascades/orphan removal, minimal Spring Data repositories with owner-scoped traversal, and PostgreSQL integration coverage for Flyway metadata/idempotence, status checks, CRUD, timestamps, FKs, uniqueness, restrictive deletion, and User A/User B ownership lookup. Local compilation passed with `mvn -B -ntp -DskipTests package`; the implementation workspace could not execute Docker/Testcontainers, so PostgreSQL-backed validation was deferred without being treated as a pass. External implementation and security review subsequently accepted P2-01 with no blocking Critical, High, or Medium finding; schema, JPA mapping, ownership normalization, restrictive deletion, scope, and ADR-0003 alignment were approved, with no additional ADR required. Implementation PR [#66](https://github.com/KennethVier/hippocampus/pull/66), head `192749d0b7f1559afdf3b9ac9d05d4c99d55540e`, passed PR quality run #129 (ID `33310849639`): `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all succeeded; `backend-quality` executed the backend tests, architecture tests, PostgreSQL/Testcontainers Flyway migrations, repository CRUD/integrity/ownership tests, and build successfully, resolving the implementation-time Docker limitation. PR #66 merged into `main` as `dbf3ac55c653e0bbb82d4393665ff4a56413d2a2`. Post-merge `main` quality run #130 (ID `33311057989`) succeeded at the merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` successful; the push-run dependency-review step was skipped and is not counted as passed. The expected hierarchy persists correctly, the schema/repository CRUD and integrity tests pass in the authoritative PostgreSQL environment, the Definition of Done is satisfied, and no current blocker remains. No API/controller, frontend, authentication/session/configuration, dependency, Material, recursive hierarchy, denormalized child ownership, or P2-02/P2-03 implementation was introduced.
- **Notes / blockers:** _None_

## P2-02 — Implement Subject CRUD use cases/API

- **Workstream:** Backend
- **Priority:** Must
- **Status:** Done
- **Goal:** Allow user-owned subject management.
- **Build:** Create create/list/get/update/archive subject use cases and REST endpoints.
- **How it works:** All queries derive authenticated owner.
- **Dependencies:** Subject schema
- **Tests / validation:** API validation and User A/B authorization tests.
- **Expected result:** Student only sees own subjects.
- **Definition of Done:** CRUD and IDOR suite pass.
- **Authority:** Documents 19,22
- **Evidence / link:** PR #68 implements the five owner-scoped Subject operations under `/api/subjects`: create, bounded ACTIVE-only list, get, update, and idempotent archive. Every use case derives `users.id` from `CurrentUser`; request DTOs contain no authoritative ownership field, repository lookups bind Subject ID to authenticated owner, and foreign/nonexistent IDs share the sanitized `404 SUBJECT_NOT_FOUND` contract. The P1-10 `OwnershipTestUsers`, `OwnershipTestRequests`, and `OwnershipAssertions` harness proves User A/User B collection isolation, foreign get/update/archive denial without protected-data leakage, denied mutation state preservation, and client `userId` non-authority. PostgreSQL remains authoritative for per-owner case-insensitive name uniqueness; the adapter recognizes only `uq_subjects_user_lower_name` through structured Hibernate constraint metadata and maps it to safe `409 SUBJECT_NAME_CONFLICT`. The list query applies owner and ACTIVE predicates before ordering by `sort_order ASC NULLS LAST`, `lower(name)`, and UUID, with page size bounded to 100. Archived Subjects remain owner-readable and owner-updatable without unarchiving, archive is idempotent, and no hard delete or descendant cascade is introduced. Quality run #133 (ID `33313937787`) exercised the PostgreSQL/Testcontainers suite but failed when class-level `@Validated` routed invalid pagination through AOP as `ConstraintViolationException`, producing `500` instead of the asserted `400`; the corrective commit removes that class-level proxy validation so Spring MVC raises `HandlerMethodValidationException`, and adds a focused MVC regression covering negative page, zero size, and size above 100. Corrective commit `bc33ffbc139f53df8dae35b61bbee4723220640c` fixed the pagination issue, after which quality run #134 (ID `33315296099`) exposed an independent Spring CGLIB failure: the lazy `JpaSubjectRepository` bean was final and therefore could not be subclass-proxied, causing repository creation failure and downstream Subject API `500` responses. The next corrective commit makes that Spring-managed adapter non-final while retaining lazy activation because datasource-free application contexts otherwise fail eagerly when no `SpringDataSubjectRepository` exists; removing all lazy wiring was explicitly tested and produced 18 additional non-Docker context errors, with no dependency cycle present. The focused post-fix suite passed 23 Subject pagination/domain/application, CurrentUser/CORS regression, and architecture tests with zero failures/errors/skips; all eight architecture tests passed. Local Maven-wrapper download and Docker/Testcontainers execution remain unavailable; system-Maven `clean verify` compiled and ran 124 tests but reported 53 environment errors from the missing Docker/Testcontainers runtime after proxy-safe wiring was restored, with zero assertion failures and zero skips. General implementation review approved API thinness, use-case/transaction responsibilities, port direction, UUID ownership, pagination, constraint translation, and scope with no unresolved blocker. Independent adversarial security review found no blocking Critical, High, or Medium issue in authentication, BOLA/IDOR, collection isolation, client ownership, denial preservation, CSRF/CORS, overposting, or exception privacy. Authoritative quality run #135 (ID `33316016291`) completed successfully on PR #68 head `0cbedb7dc80af09804510a847b12cefd20605f4e`: `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` all succeeded. The successful Docker/PostgreSQL backend job resolves the local Testcontainers limitation and provides authoritative verification for the backend tests, architecture rules, migrations, and build. Final implementation head `d5fb37fc897f5a8c229e39f74b7809b125924eb1` passed PR quality run #136 (ID `33348549071`) with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` all successful. Implementation PR [#68](https://github.com/KennethVier/hippocampus/pull/68) was merged into `main` as `dc888fcadfe081aea281f8563570ba0a0d772c50`. Post-merge `main` quality run #137 (ID `33348770634`) succeeded at that merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` successful; the push-run dependency-review step was skipped and is not counted as passed. External general implementation review and independent security review were accepted, the expected owner-scoped Subject CRUD behavior and IDOR protections are satisfied, the Definition of Done is met, and no current blocker remains.
- **Notes / blockers:** _None_

## P2-03 — Implement Topic/Subtopic CRUD use cases/API

- **Workstream:** Backend
- **Priority:** Must
- **Status:** Done
- **Goal:** Allow organization within subjects.
- **Build:** Create topic/subtopic create/list/update/archive APIs with parent ownership validation.
- **How it works:** Topic cannot be attached to another user's subject.
- **Dependencies:** Subject API
- **Tests / validation:** CRUD, invalid parent, archive tests.
- **Expected result:** Hierarchy remains ownership-safe.
- **Definition of Done:** API tests pass.
- **Authority:** Documents 18,19
- **Evidence / link:** Implemented the eight bounded Topic/Subtopic create, list, update, and idempotent archive endpoints with immutable parents, exact submitted-name preservation, duplicate sibling names, and no get/delete/restore/reparent behavior. Every use case derives the owner from `CurrentUser`; owner-aware child ports and JPA adapters qualify Topic ownership through Subject and Subtopic ownership through Topic → Subject, qualify active ancestors for create/list/update, and deliberately ignore ancestor lifecycle only for owner-authorized archive. ACTIVE-only collection SQL and count queries share identical owner/parent/ancestor predicates and deterministic name/sort-order/UUID ordering. API tests use the existing User A/B ownership harness to cover foreign parent attachment, collection isolation, denied mutation preservation, sanitized not-found behavior, ancestor archive policy, archived-child updates, duplicate names, and ownership/parent/status overposting. The existing P2-01 repositories were renamed to infrastructure-explicit Spring Data names and their PostgreSQL coverage was preserved; application/domain/API layers remain isolated by passing architecture tests. Local focused domain and architecture validation passed 10 tests with zero failures/errors/skips, and system-Maven compilation/package passed. Maven Wrapper download was unavailable because the implementation environment had no network route. System-Maven `clean verify` compiled all production and test sources and ran 130 tests with zero assertion failures and zero skips, but reported 57 environment errors because Docker/Testcontainers could not find `/var/run/docker.sock`. General implementation review approved task scope, layering, lifecycle/query semantics, proxy-safe Spring wiring, and test design with no blocking finding. Independent adversarial security review found no blocking Critical, High, or Medium issue in BOLA/IDOR design, qualified parent attachment, SQL collection isolation, ancestor eligibility, owner-aware mutation, overposting, archive-through-ancestor behavior, CSRF enforcement, or error privacy within the available source/compiled-test evidence. Authoritative PR quality run #142 (ID `33364484889`) completed successfully at reviewed head `ec3e0f8194db493c9c90750c78881734645e2a86`: `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all succeeded. The successful PostgreSQL/Testcontainers `backend-quality` job resolves the local Docker limitation and verifies the backend suite in the authoritative CI environment. Final security-coverage head `0b785c071b6f688c73b2001919ad18bff30a5aa5` added explicit unauthenticated `401`, missing-CSRF `403`, and foreign-versus-nonexistent concealment regressions for Topic and Subtopic APIs and passed PR quality run #143 (ID `33366559766`) with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful. Implementation PR [#71](https://github.com/KennethVier/hippocampus/pull/71) merged into `main` as `a880360a442c37262b5526ae65711771c5d9b5fb`. Post-merge `main` quality run #144 (ID `33367006237`) succeeded at that merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` all successful; the push-run dependency-review step was skipped and is not counted as passed. External general implementation review and independent security review were accepted, the expected ownership-safe Topic/Subtopic hierarchy and API Definition of Done are satisfied, and no current blocker remains. No migration, dependency, frontend, authentication, Material, uniqueness, recursive hierarchy, denormalized ownership, cascade, or hard-delete change was introduced.
- **Notes / blockers:** _None_

## P2-04 — Create Material and MaterialVersion foundation

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist upload lifecycle separately from learning topics.
- **Build:** Create materials/material_versions schema with storage key, statuses, active_version_id, hashes/metadata.
- **How it works:** Material belongs to user; versions are immutable source revisions.
- **Dependencies:** P1 + Flyway
- **Tests / validation:** FK/version uniqueness/status tests.
- **Expected result:** Materials can have versioned lifecycle.
- **Definition of Done:** Schema/repository tests pass.
- **Authority:** Documents 18
- **Evidence / link:** Added Flyway `V6__create_material_foundation.sql` with the authoritative `materials` and `material_versions` columns, UUID keys, timezone-aware timestamps, restrictive User → Material → MaterialVersion ownership FKs, per-Material version-number uniqueness, intrinsic nonnegative source-metadata checks, and the approved owner/status and Material/processing-status indexes. The nullable active-version pointer is protected by a composite same-Material FK from `(materials.id, materials.active_version_id)` to the candidate key `(material_versions.material_id, material_versions.id)`, so dangling and cross-Material active-version assignments fail closed without a trigger. Added scalar-UUID JPA persistence entities and two minimal Spring Data repositories; structural revision identity is non-updatable while source, processing, and activation metadata remains mutable for later ingestion. Status/type/extraction fields remain `VARCHAR`/`String` without speculative closed enums or checks, `processing_progress` remains `NUMERIC(5,2)` without an invented 0–100 constraint, and no binary column or object-storage behavior was introduced. PostgreSQL/Testcontainers coverage verifies migration metadata/idempotence, exact columns/types/nullability, named PK/FK/unique/check constraints, restrictive deletion, indexes, CRUD/timestamps, ownership/parent integrity, version uniqueness/numeric invariants, nullable metadata, representative status/type round trips, metadata mutation, and active-version same-parent integrity. Local system-Maven compilation/package passed, and the focused mapping plus full ArchUnit suite passed 10 tests with zero failures, errors, or skips. The Maven Wrapper could not download because the implementation environment had no network route, and local PostgreSQL execution was unavailable because Testcontainers could not find `/var/run/docker.sock`. General implementation review accepted P2-04 scope, exact schema, persistence boundaries, constraint/index discipline, test design, and the no-ADR assessment. Independent adversarial security review found no blocking Critical, High, or Medium issue in structural ownership, cross-Material active-version prevention, restrictive deletion, private metadata boundaries, denormalization, or scope. External implementation review found no production or test blocker and requested tracker-evidence cleanup only. Authoritative quality run #147 (ID `33378122244`) succeeded on reviewed head `3b99d08e69f5d3562ce42ec54a2a82a18dc12d88`, with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful. The successful `backend-quality` PostgreSQL/Testcontainers execution resolves the local Docker limitation and authoritatively validates the Flyway migrations, persistence/integrity tests, architecture tests, and backend build. Final reviewed implementation head `210892a4d6dfc6029a70d1e5f88a59e9031daa68` passed PR quality run #148 (ID `33380058302`) with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful. Implementation PR [#73](https://github.com/KennethVier/hippocampus/pull/73) merged into `main` as `d987c0fc19bd6c278a2fbd379dbae975e802d264`. Post-merge `main` quality run #149 (ID `33380923435`) succeeded at that merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; the push-run dependency-review step was skipped and is not counted as passed. External general implementation review and independent security review were accepted, the expected versioned Material lifecycle and schema/repository Definition of Done are satisfied, no ADR or undocumented architecture deviation is required, and no current blocker remains. No dependency, API, authentication, frontend, object storage, upload, MaterialTopicLink, ProcessingJob, ingestion, RAG, AI, public URL, filesystem, or database-blob change was introduced. P2-05 remains Not Started and no Phase 2 gate was changed.
- **Notes / blockers:** _None_

## P2-05 — Implement object-storage port

- **Workstream:** Storage
- **Priority:** Must
- **Status:** Done
- **Goal:** Separate binary storage from DB.
- **Build:** Create BinaryObjectStore port + local filesystem/local S3-compatible implementation for development.
- **How it works:** Backend stores opaque storage key; user filename is display metadata only.
- **Dependencies:** Material schema
- **Tests / validation:** Contract tests: put/get/delete, traversal-safe keys.
- **Expected result:** Original file can be stored/retrieved locally without DB blob.
- **Definition of Done:** Storage contract tests pass.
- **Authority:** Documents 17,21,22
- **Evidence / link:** Added the provider-neutral `BinaryObjectStore` materials port with streaming put/get and idempotent delete, exact declared-length enforcement, caller-owned stream lifecycle, replacement semantics, typed missing-object behavior, and safe infrastructure-failure translation. Added an immutable `BinaryObjectKey` that preserves accepted hierarchical ASCII keys exactly while rejecting empty/dot/traversal segments, absolute and Windows/UNC-style paths, backslashes, controls, percent-encoded-looking text, invalid characters, and excessive segment/key lengths without decoding or mutation. Added one JDK-only development `FileSystemBinaryObjectStore`; it verifies a configured real root, confines logical segments beneath it, rejects symbolic-link roots/ancestors/targets, creates parents one segment at a time, stages bounded writes in the verified target directory, consumes at most declared length plus one verification byte, cleans failed staging files, preserves an existing final object when streaming fails, attempts atomic replacement with a documented same-filesystem fallback, and never recursively deletes. Typed filesystem configuration activates only for explicit `hippocampus.storage.backend=filesystem` under `local & !pilot`; focused configuration tests prove local enablement, pilot disablement, both local/pilot profile orders disablement, missing-backend disablement, safe invalid/symlink-root failure, and datasource-free isolation. `application-local.yml` supplies the explicit backend and overridable user-home development root; base and pilot configuration are unchanged. No Maven/Docker/dependency, database/migration/entity/repository, API/upload, authorization, key-generation policy, frontend, public URL, telemetry, or R2/S3 provider implementation was introduced; the private PILOT R2 adapter remains deferred and no ADR is required. System-Maven focused validation passed 55 tests with zero failures, errors, or skips, including the existing eight ArchUnit tests plus key, binary contract, length-bound, staging, traversal, root/symlink, stream-lifecycle, delete, and configuration coverage. Maven Wrapper validation was unavailable because its distribution download had no network route. System-Maven `clean verify` compiled all sources and ran 192 tests with zero assertion failures and zero skips, but ended with 70 PostgreSQL/Testcontainers environment errors because Docker and `/var/run/docker.sock` were unavailable; all P2-05 tests passed in that run. General implementation review approved P2-05 scope, module/port ownership, provider-neutral streaming contract, exact-length bound, confined staged filesystem behavior, honest atomic-move fallback, fail-closed pilot wiring, dependency discipline, and tests with no unresolved blocker. Independent adversarial security review found no blocking Critical, High, or Medium finding within the P2-05 source and executed evidence for CWE-22/CWE-73 traversal and path control, CWE-59 link following, unsafe delete/root escape, separator confusion, bounded writes, staging cleanup, safe errors, pilot defaults, public exposure, and credentials; portable filesystem TOCTOU/reparse-point races remain a documented residual limitation of this controlled development adapter and are not represented as eliminated. Authoritative quality run #152 (ID `33386739533`) succeeded at reviewed implementation head `378329205fc250dfcad7251b79faf367d97911f9`, with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful. The successful `backend-quality` job resolves the implementation environment's missing-Docker/Testcontainers limitation and authoritatively validates the PostgreSQL/Testcontainers/backend suite. External review found no production-code behavioral blocker and no test blocker; its only requested changes were the `BinaryObjectStore` declared-length Javadoc precision and this tracker-evidence cleanup. Final reviewed implementation head `30afe32f6d942b89669c5a1534b4a75a4cccade6` passed PR quality run #153 (ID `33387623240`) with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful. Implementation PR [#75](https://github.com/KennethVier/hippocampus/pull/75) merged into `main` as `6740f6f5f044cee2ff790d2dac3c2860a207fc64`. Post-merge `main` quality run #154 (ID `33388013810`) succeeded at that merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; the push-run dependency-review step was skipped and is not counted as passed. External general implementation review and independent security review were accepted, the expected local original-file storage behavior and storage-contract Definition of Done are satisfied, no ADR or undocumented architecture deviation is required, and no current blocker remains. The production/PILOT R2 adapter remains intentionally deferred and does not block P2-05.
- **Notes / blockers:** _None_

## P2-06 — Implement upload initialization endpoint

- **Workstream:** Backend
- **Priority:** Must
- **Status:** Done
- **Goal:** Accept supported material and create processing placeholder.
- **Build:** Multipart endpoint validates basic limits/type, stores original, creates Material + v1 + initial state/job placeholder.
- **How it works:** HTTP returns quickly; does not parse whole document.
- **Dependencies:** Object store + material schema
- **Tests / validation:** Multipart API tests: valid, empty, unsupported, oversized synthetic.
- **Expected result:** Upload returns PROCESSING/UPLOADED metadata promptly.
- **Definition of Done:** API and storage tests pass.
- **Authority:** Documents 19,21
- **Evidence / link:** Implementation PR [#77](https://github.com/KennethVier/hippocampus/pull/77) implements authenticated, CSRF-protected `POST /api/materials` multipart intake for exactly one `file` part. Preliminary declared-MIME routing accepts `application/pdf`, `image/jpeg`, `image/png`, and `text/plain` as provisional untrusted transport metadata and returns `201 Created` without exposing a storage key or premature `Location` header. Ownership derives exclusively from `CurrentUser`; no client-controlled user ID, owner ID, material/version ID, storage key, or storage path is authoritative. The upload path streams `MultipartFile.getInputStream()` through the existing `BinaryObjectStore` without whole-file `getBytes()`/`readAllBytes()` buffering. Storage uses an independent opaque server-generated UUID key under `materials/{uuid}/original`; the original filename does not participate in the authoritative storage key, and existing Hibernate-generated Material and MaterialVersion UUID semantics remain unchanged. One Material and one MaterialVersion at version 1 are persisted through a short transactional relational adapter after original-object storage succeeds. `Material.storage_key` remains null, `MaterialVersion.storage_key` stores the original-object key, `Material.status` and `MaterialVersion.processing_status` are `UPLOADED`, and `processing_progress`, `active_version_id`, and `activated_at` remain null. No `ProcessingJob` schema/entity/queue is introduced; the version-1 `UPLOADED` state is the P2-06 durable processing placeholder until Phase 3 processing begins. Storage failure produces no relational creation; relational failure after successful storage triggers best-effort idempotent object deletion, and compensation failure cannot produce false success. Upload composition requires `CurrentUser`, `BinaryObjectStore`, and `MaterialUploadPersistence`; datasource-free/storage-only/persistence-only contexts remain bootable without the upload route, and pilot remains fail-closed with no local filesystem upload fallback. Review remediation added deterministic pre-controller `MaxUploadSizeExceededException` handling with sanitized `413 UPLOAD_TOO_LARGE`, validates Spring Boot multipart transport limits against the application upload limit, and adds PostgreSQL/Testcontainers evidence that forced MaterialVersion persistence failure rolls back both Material and MaterialVersion rows. Tests cover valid PDF/JPEG/PNG/text uploads, missing/repeated/empty/unsupported/oversized requests, authentication and CSRF rejection, multi-user same-filename ownership/key isolation, real filesystem object round-trip, relational persistence and rollback, storage/database compensation, configuration composition, and architecture boundaries. External implementation review approved the P2-06 runtime implementation after remediation and found no remaining production-code blocker; security-focused review found no blocking Critical, High, or Medium issue in the reviewed authentication, CSRF, ownership, storage-key, upload-size/resource-bound, compensation, error-privacy, and pilot fail-closed surface. Authoritative PR quality run #158 (ID `33400021044`) succeeded on reviewed implementation head `ba9f9f5a747afb0ee2d513b610f05d304628e933`, with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; `backend-quality` executed the backend tests, architecture tests, PostgreSQL/Testcontainers migrations/integration tests, and backend build. Final PR head `fe6024cd85e61ad696878ce9495da39be8cdaa44` passed quality run #171 (ID `33407386439`) with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; the PR `security` job completed both commit-range secret scanning and introduced-dependency review successfully. Implementation PR #77 was externally approved and merged into `main` as `39a4842f442984312c256e7e82ec1f83b7a769ec`. Post-merge `main` quality run #172 (ID `33407932193`) succeeded at that merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; `backend-quality` ran backend tests, architecture tests, migrations, and build, and the push-run dependency-review step was skipped and is not counted as passed. No migration, new Maven dependency, frontend, Tika/PDFBox, ProcessingJob/P3-01, R2, P2-07, or P2-11 implementation was introduced; no ADR or undocumented architecture deviation is required. External review is accepted, the expected upload behavior and API/storage Definition of Done are satisfied, final merge and authoritative CI evidence are recorded, and no current blocker remains.
- **Notes / blockers:** _None_

## P2-07 — Implement material list/detail/delete

- **Workstream:** Backend
- **Priority:** Must
- **Status:** Done
- **Goal:** Let student manage uploaded resources.
- **Build:** Create list/detail/delete APIs including status and metadata.
- **How it works:** Delete immediately removes future retrieval eligibility when later indexes exist.
- **Dependencies:** Material foundation
- **Tests / validation:** Authorization, pagination, delete-state tests.
- **Expected result:** Student sees only own materials and can remove them.
- **Definition of Done:** CRUD + ownership tests pass.
- **Authority:** Documents 18,22
- **Evidence / link:** Implementation PR [#79](https://github.com/KennethVier/hippocampus/pull/79) delivered authenticated owner-scoped material list/detail/delete APIs with bounded SQL pagination, privacy-minimal responses, indistinguishable `MATERIAL_NOT_FOUND` handling for foreign/deleted/missing resources, and CSRF-protected idempotent logical deletion. The reviewed final head `72074726d64c69c02b53e37ad3fe49dab6c19e64` uses an atomic owner-qualified lifecycle update that sets `status = DELETED`, clears `active_version_id`, and advances `updated_at` exactly once; repeated DELETE returns success without rewriting the lifecycle timestamp. PostgreSQL/Testcontainers integration coverage verifies ownership isolation, pagination, response privacy, authentication, CSRF, foreign-mutation preservation, delete state, MaterialVersion preservation, immediate list/detail concealment, lifecycle timestamp advancement, and repeated-delete timestamp stability. External general implementation review verdict: **APPROVED**. Independent adversarial security review verdict: **SECURITY PASS** for the P2-07 changed surface, with no unresolved blocking Critical, High, or Medium finding. Authoritative PR quality run #185 (ID `33465960000`) succeeded on the reviewed head with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; the PR `security` job completed explicit commit-range secret scanning and introduced-dependency review successfully. PR #79 merged into `main` as `8e3892bc9c9d22aa2bd54e5685318181a7c19afe`. Post-merge `main` quality run #186 (ID `33466272574`) succeeded at that merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; the push-run dependency-review step was skipped and is not counted as passed. No migration, dependency, frontend, object-store deletion, MaterialVersion mutation, MaterialTopicLink/P2-08, upload hardening/P2-11, ProcessingJob, ingestion, RAG, or AI scope was introduced. Documents 18 and 22 remain satisfied, no ADR or undocumented architecture deviation is required, the expected owner-private material management behavior and CRUD/ownership Definition of Done are satisfied, and no current blocker remains.
- **Notes / blockers:** _None_

## P2-08 — Create MaterialTopicLink

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Keep Material ≠ Topic while allowing mappings.
- **Build:** Create material_topic_links with origin/status/version/node optional references.
- **How it works:** Mapping is many-to-many and validates same-user ownership.
- **Dependencies:** Subject/topic + material
- **Tests / validation:** Cross-user mapping rejection, duplicate-active-link tests.
- **Expected result:** A material can support many topics and vice versa.
- **Definition of Done:** Schema/use-case tests pass.
- **Authority:** Documents 14,18
- **Evidence / link:** Implementation PR [#82](https://github.com/KennethVier/hippocampus/pull/82) delivered Flyway `V7__create_material_topic_links.sql`, the owner-scoped `CreateUserSelectedMaterialTopicLink` application use case, one atomic JDBC persistence adapter, Spring auto-configuration, and focused domain/application/PostgreSQL security-negative and integrity tests. Earlier PR runs #189 and #190 exposed Spring composition/proxy-ordering and PostgreSQL JDBC typing/timestamp defects; those defects were remediated before final review. Final reviewed PR head `1951322d8ea6eb783df40f25ed90009e503eb29c` passed authoritative PR quality run [#192](https://github.com/KennethVier/hippocampus/actions/runs/33476537114) (ID `33476537114`) with `backend-quality`, `frontend-quality`, `auth-e2e`, automated `security`, and `phase1-gate` all successful; the PR `security` job completed explicit commit-range secret scanning and introduced-dependency review successfully. External general implementation review verdict: **APPROVED**. Independent adversarial security review verdict: **SECURITY PASS**, recorded in PR #82 final review comment #5489767193 after review of ownership/BOLA isolation, foreign/missing concealment, MaterialVersion integrity, deleted-Material fail-closed behavior, SQL parameterization, server-owned `USER_SELECTED`/`ACTIVE` provenance, duplicate-active/concurrency integrity, restrictive DB constraints, Phase-2 DocumentNode disablement, and the absence of new dependency/secret/API/frontend/upload/AI/RAG exposure. The implementation remains aligned with Documents 14, 18, 19, and 26; no ADR or undocumented architecture deviation is required, and P3-05 retains ownership of actual DocumentNode schema/integration. PR #82 merged into `main` as `cc58fbd40fee3e034c42e8731c7a0be4f9534ef1`. Post-merge `main` quality run [#193](https://github.com/KennethVier/hippocampus/actions/runs/33477254228) (ID `33477254228`) succeeded at that exact merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` successful; the push-run dependency-review step was skipped and is not counted as passed. The expected many-to-many owner-safe mapping behavior is established, schema/use-case tests and PostgreSQL/Testcontainers integrity/concurrency coverage are green, the Definition of Done is satisfied, final review/security/merge/CI evidence is factual, and no current blocker remains.
- **Notes / blockers:** _None_

## P2-09 — Build Subjects and Topics UI

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Make organization usable without feature overload.
- **Build:** Create subject list, subject detail, topic cards/forms, archive interactions.
- **How it works:** Primary CTA from topic is future Study Mission, not tool selector.
- **Dependencies:** Subject/topic APIs
- **Tests / validation:** RTL + Playwright CRUD journey.
- **Expected result:** Student organizes study areas cleanly.
- **Definition of Done:** Desktop/mobile CRUD flow passes.
- **Authority:** Documents 20
- **Evidence / link:** Implementation PR [#84](https://github.com/KennethVier/hippocampus/pull/84) delivered the responsive authenticated `/subjects` Subject CRUD/pagination screen and `/subjects/:subjectId` Subject context with ACTIVE-parent-gated Topic CRUD/pagination, using the feature-local `learning-organization` boundary, TanStack Query server state, centralized CSRF-capable `apiClient`, runtime Zod response validation, separate RHF/Zod Subject/Topic forms, existing accessible UI primitives, and token-based responsive styling. The reviewed implementation keeps `/topics/:topicId` as a placeholder, exposes no Subject sort-order control (create sends `sortOrder: null`; update preserves the authoritative loaded value), does not query or mutate Topics for an owned archived Subject, and leaves Subtopics, Study Missions, Materials, AI/RAG, Tailwind, backend changes, global server-state, and P2-10+ outside scope. Initial PR run #196 (`33484201179`) exposed an ambiguous Playwright heading locator; later run #199 (`33486002845`) exposed a React Strict Mode dialog-composition defect during the real CRUD journey. Both and the external-review form/error/API-test findings were remediated before final approval. Final reviewed PR head `434104486b5f07095b8f2c64282e1d34ea8c8994` passed authoritative PR quality run [#201](https://github.com/KennethVier/hippocampus/actions/runs/33486517691) (ID `33486517691`) with `frontend-quality`, `backend-quality`, automated `security`, `auth-e2e`, and `phase1-gate` all successful. `frontend-quality` passed locked install, lint, typecheck, the full Vitest/RTL suite, production build, and npm audit; the PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. The real browser job ran three non-skipped tests: the existing authoritative two-session isolation journey plus the full P2-09 organization CRUD journey on desktop Chromium and mobile Chromium. External general implementation re-review verdict: **APPROVED**. Independent adversarial security review verdict: **SECURITY PASS** for the P2-09 changed surface, after review of protected-route/session boundaries, centralized cookie/CSRF handling, server-authoritative ownership/BOLA assumptions, UUID/path handling, foreign/missing concealment, archived-parent gating, XSS-safe React text rendering, absence of private browser persistence, runtime response validation, safe errors, and the introduced dependencies; the final verdict is recorded in PR review ID `5076656122`. GitHub formal self-approval was unavailable because the connected account is the PR author; that platform restriction is not counted as a review failure. PR #84 merged into `main` as `c0ccba23353f80b1c3d35992f3aa060852bba47b`. Post-merge `main` quality run [#202](https://github.com/KennethVier/hippocampus/actions/runs/33495646422) (ID `33495646422`) succeeded on that exact merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` successful. The push-run dependency-review step was skipped and is not counted as passed; introduced-dependency review already passed on PR run #201. The expected student organization behavior is established, the desktop/mobile CRUD Definition of Done is satisfied, no ADR or undocumented architecture deviation is required, and no current blocker remains.
- **Notes / blockers:** _None_

## P2-10 — Build Materials UI and upload transfer progress

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Provide simple upload lifecycle.
- **Build:** Create materials list, file picker/drop zone, transfer progress, metadata and delete UI.
- **How it works:** Transfer progress is distinct from backend processing progress.
- **Dependencies:** Material APIs
- **Tests / validation:** Component/E2E upload tests.
- **Expected result:** Student can upload and see accepted file immediately.
- **Definition of Done:** Upload journey passes.
- **Authority:** Documents 20,21
- **Evidence / link:** Implemented the authenticated `/materials` and `/materials/:materialId` experiences with a feature-local Materials boundary, TanStack Query list/detail ownership, one-based URL pagination backed by bounded 12-item API pages, strict Zod validation for nullable normal Material metadata and the distinct upload response, accessible native file selection plus supplementary single-file drop behavior, factual upload acceptance metadata, concealed unavailable-resource handling, and confirmation-gated logical deletion. Added a centralized progress-capable `XMLHttpRequest` multipart path without a dependency or global fetch replacement; it reuses centralized CSRF acquisition, credentials, controlled headers, safe response/ProblemDetail normalization, correlation IDs, AbortSignal behavior, exact expected `201` enforcement, browser-owned multipart boundaries, and determinate/indeterminate request-transfer events. The local discriminated upload state keeps transfer completion separate from backend acceptance (`Uploading` -> `Finishing upload` -> validated `201` acceptance), performs no automatic retry, inserts no upload DTO into normal Material caches, and refetches only authoritative Material lists. Extended private-session cleanup with an in-memory callback registration seam that aborts active non-Query work before query cancellation/cache clearing, isolates throwing callbacks, guarantees cache clearing even when cancellation fails, and prevents stale User A upload completion from restoring private UI/cache state. Focused Vitest evidence passed: API client 54 tests, Materials API 9 tests, upload reducer 5 tests, Materials RTL 8 tests, and private cleanup 6 tests. Full frontend validation passed 182 tests across 13 files, TypeScript typecheck, ESLint, and production build. Playwright adds the real upload/detail/confirmation/delete journey for desktop and mobile Chromium using a tiny deterministic text fixture and does not assert transient transfer timing. GitHub Actions quality run #208 successfully executed all five real browser tests, including the Materials upload/open/delete journey on desktop and mobile Chromium; run #208 was not an overall passing quality run because frontend-quality exposed the corrected test synchronization defect. General implementation review verdict: **APPROVED** after ensuring cancellation failure cannot strand session teardown and unavailable list deletion reconciles authoritative state. Independent adversarial security review verdict: **SECURITY PASS** for the changed frontend surface, with no unresolved Critical, High, or Medium finding across cookie/CSRF ownership, controlled headers, XHR settlement/abort behavior, error/body/secret non-disclosure, hostile filename rendering, BOLA-concealed resource behavior, MIME authority, unsafe retry, browser persistence, and shared-device cleanup; this scoped verdict does not claim absolute security. No backend, migration, workflow, package dependency/lockfile, object-storage configuration, telemetry, processing, AI/RAG, P2-11, P2-12, or P2-13 implementation was introduced, and no ADR is required. Final completion evidence: implementation PR [#88](https://github.com/KennethVier/hippocampus/pull/88) at final reviewed head `59fd38497ec4cf6d41d604a2710796b923e44a53` passed authoritative PR quality run [#209](https://github.com/KennethVier/hippocampus/actions/runs/33541679135) (ID `33541679135`) with `frontend-quality`, `backend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; `auth-e2e` ran five non-skipped tests, including the Materials upload/open/delete journey on desktop and mobile Chromium. PR #88 merged into `main` as `53bc051098bd42351726dec9e8f24572440f335d`. Post-merge `main` quality run [#210](https://github.com/KennethVier/hippocampus/actions/runs/33542761927) (ID `33542761927`) succeeded on that exact merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` successful. The push-run dependency-review step was skipped and is not counted as passed; introduced-dependency review already passed on PR run #209. External general implementation review remains **APPROVED**, independent adversarial security review remains **SECURITY PASS**, the upload journey Definition of Done is satisfied, no current blocker remains, and no ADR or undocumented architecture deviation is required.
- **Notes / blockers:** _None_

## P2-11 — Harden upload intake baseline

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Reject obvious malicious/invalid input before parsing.
- **Build:** Validate filename as metadata, MIME via Tika/content, size and supported types; safe generated storage keys.
- **How it works:** Input cannot select paths or bypass type checks.
- **Dependencies:** Upload API
- **Tests / validation:** Path traversal filename, disguised MIME, empty/corrupt/basic limit tests.
- **Expected result:** Unsafe intake is rejected safely.
- **Definition of Done:** Security fixture tests pass.
- **Authority:** Documents 21,22,25
- **Evidence / link:** Local implementation on branch `feat/p2-11-upload-intake-hardening` adds byte-content upload inspection before storage using `org.apache.tika:tika-core:4.0.0`, with a `MaterialContentInspector` port and Tika adapter behind the existing materials application boundary. Actual detected MIME is authoritative for accepted material type, while a specific browser-declared supported MIME that contradicts detected content fails closed with sanitized `415 UPLOAD_TYPE_MISMATCH`; missing, blank, and generic `application/octet-stream` declarations remain acceptable when actual content is supported. Intake rejects empty and oversized uploads before inspection, unsupported detected content with `415 UPLOAD_TYPE_UNSUPPORTED`, basic invalid/readability failures such as PDF content missing required intake markers with sanitized `400 UPLOAD_CONTENT_INVALID`, and stream length/read failures without leaking parser internals. Original filenames remain metadata only, including path-like names, and storage continues to use opaque server-generated `materials/{uuid}/original` keys. Added fixtures and focused tests for valid PDF/JPEG/PNG/text, generic/missing declarations, disguised MIME, corrupt PDF, unsupported ZIP-like content, empty/oversized limits, path traversal filename metadata, repeatable stream inspection/store behavior, auth/CSRF preservation, safe error bodies, configuration wiring, and dependency resolution. Local validation passed: `.\mvnw.cmd '-Dtest=UploadMaterialTests,MaterialUploadControllerWebTests,MaterialUploadExceptionHandlerTests,MaterialUploadConfigurationTests,TikaMaterialContentInspectorTests' test` (27 tests, 0 failures); `.\mvnw.cmd '-Dtest=BinaryObjectKeyTests,FileSystemBinaryObjectStoreTests,HippocampusArchitectureTests' test` (48 tests, 0 failures, 3 environment/capability skips); `.\mvnw.cmd dependency:tree '-Dincludes=org.apache.tika:tika-core,commons-io:commons-io,org.commonmark:*'` resolved Tika 4.0.0, commons-io 2.22.0, and existing CommonMark dependencies successfully. `.\mvnw.cmd '-Dtest=MaterialUploadControllerIntegrationTests' test` could not execute in this local environment because Testcontainers could not find a valid Docker environment; this is not counted as passing and must be validated in Docker-capable CI or another authoritative environment before `Done`. No Phase 3 parser, ingestion job, OCR, RAG, AI, frontend, schema, object-storage configuration, or upload-and-chat scope was introduced. No ADR or undocumented architecture deviation is required. Final completion evidence: implementation PR [#90](https://github.com/KennethVier/hippocampus/pull/90) at final reviewed head `aa0afaaec975dd8eab97dcb2e0bf4eb37416ed32` received external general implementation review **APPROVED** (review ID `5085332219`) after contradictory declared-MIME remediation, and independent adversarial review **SECURITY PASS** (review ID `5085370027`) scoped to the P2-11 changed surface. Authoritative PR quality run [#215](https://github.com/KennethVier/hippocampus/actions/runs/33587859136) (ID `33587859136`) succeeded with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate`; Docker-capable `backend-quality` resolved the local Docker/Testcontainers limitation, and the PR `security` job passed the introduced-dependency review for Tika. PR #90 merged into `main` as `4bd0fa52907c7c077305064615d429d7be7755d5`. Post-merge `main` quality run [#216](https://github.com/KennethVier/hippocampus/actions/runs/33588491769) (ID `33588491769`) succeeded on that merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate`; its push-run introduced-dependency-review step was skipped and is not counted as passing. The applicable introduced-dependency review passed on PR run #215. The security-fixture Definition of Done is satisfied, no current blocker remains, and no ADR or undocumented architecture deviation is required.
- **Notes / blockers:** _None_

## P2-12 — Add material lifecycle telemetry

- **Workstream:** Observability
- **Priority:** Should
- **Status:** Done
- **Goal:** Make uploads diagnosable.
- **Build:** Log/metric material accepted/rejected/deleted and status changes using IDs only.
- **How it works:** No source content or secrets in logs.
- **Dependencies:** Material lifecycle
- **Tests / validation:** Inspect logs; privacy grep tests.
- **Expected result:** Operations can diagnose upload lifecycle.
- **Definition of Done:** Telemetry fields documented/tested.
- **Authority:** Documents 24
- **Evidence / link:** Implementation PR [#92](https://github.com/KennethVier/hippocampus/pull/92) adds a narrow `MaterialLifecycleTelemetry` port with Micrometer/ECS structured-log infrastructure for upload accepted, upload rejected, operational upload failure, actual material deletion, and the currently factual `UPLOADED` / `DELETED` status transitions. Upload acceptance is emitted only after object storage succeeds and transactional relational Material/MaterialVersion persistence returns with authoritative IDs. Upload rejection/failure telemetry is owned once by `MaterialUploadExceptionHandler`, including transport-level oversized multipart rejection, with invalid intake separated from storage/persistence operational failures. Deletion persistence distinguishes `DELETED`, `ALREADY_DELETED`, and `NOT_FOUND`; repeated idempotent DELETE emits no second lifecycle transition, foreign/missing resources remain concealed, and committed deletion telemetry is deferred by infrastructure to transaction `afterCommit`. General-review remediation prevents an active transaction without synchronization from emitting premature pre-commit lifecycle telemetry. Structured logs use only allowlisted IDs, server-owned states/error codes, and the existing validated correlation ID; filenames, titles, source content, storage keys/paths, emails, sessions/cookies, CSRF/Authorization values, raw MIME metadata, and raw exception messages are excluded. Metrics use only finite server-owned `reason`, `scope`, and `status` tags and never resource/user/correlation IDs. No dependency, migration, frontend, ProcessingJob, Phase 3 ingestion, RAG/AI telemetry, or external observability infrastructure was introduced. Final reviewed code head `5cb0de5a686fc3ff353cedd3f354e04b72696be5` received external general implementation review **APPROVED** (review ID `5085727123`) and independent adversarial review **SECURITY PASS** (review ID `5085731130`) with no unresolved blocking Critical, High, or Medium finding. Final PR head `0e7a19b5bb8d6ead51bf6b7f05a1b6c7a81c1f65` passed authoritative PR quality run [#222](https://github.com/KennethVier/hippocampus/actions/runs/33593914104) (ID `33593914104`) with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful; the PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. PR #92 merged into `main` as `5dd43b6560731a8f26b7785482dceb88aaff9de4`. Post-merge `main` quality run [#223](https://github.com/KennethVier/hippocampus/actions/runs/33594428285) (ID `33594428285`) succeeded on that exact merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` all successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #222. The expected privacy-safe diagnosable lifecycle behavior and telemetry-field Definition of Done are satisfied, no current blocker remains, and no ADR or undocumented architecture deviation is required.
- **Notes / blockers:** _None_

## P2-13 — Phase 2 end-to-end gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove private learning organization and upload lifecycle.
- **Build:** Run create subject/topic, upload file, link/delete, cross-user checks.
- **How it works:** All components operate together.
- **Dependencies:** All P2 tasks
- **Tests / validation:** Playwright + backend integration.
- **Expected result:** Student can organize private materials safely.
- **Definition of Done:** Phase gate green.
- **Authority:** Documents 26
- **Evidence / link:** Implementation PR [#94](https://github.com/KennethVier/hippocampus/pull/94) adds gate-only acceptance evidence with no production behavior change. Exact reviewed implementation head `f33bd6cf1d845e64d6d6e89fde3ef3f4043e583b` adds a PostgreSQL-backed `Phase2EndToEndGateIntegrationTests` that composes the real Subject/Topic APIs, upload/storage/persistence path, the existing owner-scoped `CreateUserSelectedMaterialTopicLink` application use case, User A/User B cross-user denial, logical Material deletion, and deleted-Material fail-closed linking; MaterialTopicLink is intentionally exercised at the application boundary because Phase 2 has no student-facing link endpoint/UI and no test-only transport was introduced. The same head adds one coherent real-browser Playwright journey in `phase2.spec.ts`: User A creates a Subject and Topic and uploads a Material; User B receives sanitized not-found responses for the foreign Subject/Material and cannot see User A names in owner-scoped lists; User A then deletes the Material and it becomes immediately unavailable, with browser authentication state absent from local/session storage. A new fail-closed `phase2-gate` GitHub Actions job requires `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and the existing `phase1-gate` to succeed. Authoritative PR quality run [#226](https://github.com/KennethVier/hippocampus/actions/runs/33596085630) (ID `33596085630`) succeeded at the exact implementation head with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` all successful; backend logs confirm `Phase2EndToEndGateIntegrationTests` executed 1 test with 0 failures/errors/skips inside a successful 260-test backend build, and auth-e2e logs confirm the new `phase2.spec.ts` journey executed non-skipped as part of 9 passing Playwright tests. The PR security job passed explicit commit-range secret scanning and introduced-dependency review. External general implementation review verdict: **APPROVED**, PR comment ID `5505109346`. Independent adversarial security review verdict: **SECURITY PASS**, PR comment ID `5505113377`, with no unresolved blocking Critical, High, or Medium finding in the changed gate surface. No dependency, migration, production Java/API, frontend feature behavior, ProcessingJob, Phase 3 ingestion, RAG/AI, or undocumented architecture deviation was introduced; no ADR is required. Final PR head `c35b6ab2e605def3b6d7f272422ba517aed68b5b` passed exact-final-head quality run [#227](https://github.com/KennethVier/hippocampus/actions/runs/33596931476) (ID `33596931476`) with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` all successful; the PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. PR #94 merged into `main` as `a58e48251fefb6a74d635089296a883c9c10418c`. Post-merge `main` quality run [#228](https://github.com/KennethVier/hippocampus/actions/runs/33603700687) (ID `33603700687`) succeeded on that exact merge commit with all six jobs successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #227. The external general implementation review remains **APPROVED** (PR comment ID `5505109346`) and the independent adversarial security review remains **SECURITY PASS** (PR comment ID `5505113377`). The P2-13 expected private organization/upload lifecycle behavior and phase-gate Definition of Done are satisfied, Document 26 Phase 2 exit criteria are met, no current blocker remains, and no ADR or undocumented architecture deviation is required.
- **Notes / blockers:** _None_

# Phase 3 — File Processing & Ingestion

**Primary goal:** Large/mixed medical files become structured, traceable chunks/visuals through durable processing.

**Milestone:** M1 — Material Workspace

**Implementation items:** 18

**Phase Gate State:** PASS

**Phase Gate Evidence:** P3-01 through P3-18 are Done, including the explicit P3-18 large-material gate. PR [#141](https://github.com/KennethVier/hippocampus/pull/141) validated the integrated Phase 3 pipeline on a deterministic 601-page mixed PDF across extraction, structure detection, visual extraction/context, normalization, hierarchy-aware chunking, heartbeat/restart/reclaim, exact retry identity, and the pre-index readiness boundary. Exact-head quality run [#402](https://github.com/KennethVier/hippocampus/actions/runs/34741572796) (ID `34741572796`) succeeded on `efe7989305a26162906bd697a974552a9a885647` with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and the new `phase3-gate` all successful; the isolated Phase 3 job installed and validated Tesseract, ran `LargeMaterialProcessingGateIT` with `-Xmx768m`, and passed. Local CI-parity validation also passed the exact large-material gate (1 test, 0 failures/errors/skips) and full `clean verify` (756 tests, 0 failures, 0 errors, 8 skips, executable JAR built). External general implementation review found no unresolved blocker, and the independent `hippocampus-security-vulnerability-review` verdict is **SECURITY PASS** with no unresolved blocking Critical, High, or Medium finding in the P3-18 changed surface. PR #141 merged into `main` as `50e9cde7e849178d6e63fbbcecaf23b967db9780`. The Phase 3 outcome is therefore satisfied: large/mixed medical material reaches a durable, structured, traceable pre-index state with bounded processing and restart-safe outputs, no Phase 4 EMBED job is created, no undocumented architecture deviation is known, and no current Phase 3 blocker remains.

## P3-01 — Create ProcessingJob schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist durable pipeline state.
- **Build:** Create processing_jobs table/entity with type,status,priority,progress,attempts,locks,next_attempt,heartbeat/error fields.
- **How it works:** Worker state survives restarts.
- **Dependencies:** P2 materials
- **Tests / validation:** Migration/constraint tests.
- **Expected result:** Jobs can be claimed/retried durably.
- **Definition of Done:** Schema tests pass.
- **Authority:** Documents 18,21
- **Evidence / link:** P3-01 durable ProcessingJob persistence foundation was implemented in PR [#96](https://github.com/KennethVier/hippocampus/pull/96). The final reviewed PR head `9d6950c31c9c23db27c9bc932bb1df632469c7f8` includes additive Flyway migration `V8__create_processing_jobs.sql`, finite ProcessingJob status/type vocabularies, the `ProcessingJobEntity`, PostgreSQL/JPA schema and persistence coverage, heartbeat storage, `processing_version`, restrictive `users` / `material_versions` foreign keys, numeric/attempt constraints, active-only `(material_version_id, job_type, processing_version)` uniqueness, and durable identity immutability while deliberately deferring job claiming, worker execution, dispatching, extraction/OCR/chunking/embedding/indexing, APIs, frontend work, and P3-02+ behavior. Exact-head PR quality run [#235](https://github.com/KennethVier/hippocampus/actions/runs/33648345540) (ID `33648345540`) succeeded on that exact head with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` successful; its PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. Final general implementation review verdict is **APPROVED** (review ID `5091819222`) and the independent adversarial security review verdict is **SECURITY PASS** (review ID `5091827297`), with no unresolved blocking Critical, High, or Medium finding. PR #96 merged into `main` as `6caf06fdb764320642930bf4fed6539466080079`. Post-merge `main` quality run [#236](https://github.com/KennethVier/hippocampus/actions/runs/33650463984) (ID `33650463984`) completed successfully on that exact merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` all successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #235. P3-01 Definition of Done is satisfied: the schema/migration/constraint and persistence tests are green, no new dependency or undocumented architecture deviation was introduced, and no ADR is required. Phase 3 remains unevaluated because its phase gate is owned by P3-18.
- **Notes / blockers:** _None_

## P3-02 — Implement atomic job claiming

- **Workstream:** Processing
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent duplicate worker execution.
- **Build:** Implement PostgreSQL FOR UPDATE SKIP LOCKED claim transaction.
- **How it works:** Worker marks RUNNING/lock fields then commits before work.
- **Dependencies:** ProcessingJob
- **Tests / validation:** Two-worker concurrency integration test.
- **Expected result:** Only one worker claims a job.
- **Definition of Done:** Concurrency test passes.
- **Authority:** Documents 21,25
- **Evidence / link:** P3-02 atomic PostgreSQL job claiming was implemented in PR [#99](https://github.com/KennethVier/hippocampus/pull/99). The final reviewed PR head `ded5b7763a6df828ce26521ce177113eadc40124` implements a short proxy-safe application-owned claim transaction, immutable `ClaimedProcessingJob` domain result, narrow claim port, and one parameterized PostgreSQL CTE using `FOR UPDATE ... SKIP LOCKED` to atomically claim eligible `PENDING` jobs, increment `attempt_count`, set `RUNNING` / lock metadata / first `started_at`, preserve heartbeat, exclude jobs for already-`DELETED` Materials, and select deterministically by `created_at ASC, id ASC`; additive Flyway V9 adds the PENDING/attempt-eligible FIFO claim index. Real PostgreSQL/Testcontainers coverage separately proves exactly-one ownership under a two-worker same-job race and genuine `SKIP LOCKED` forward progress by holding the first candidate locked while another worker claims the next row, plus ineligible-state, attempt-limit, deleted-Material, null-version, FIFO, worker-ID validation, migration/index, transaction-proxy, and failure-propagation behavior. Exact-final-head PR quality run [#242](https://github.com/KennethVier/hippocampus/actions/runs/33666033867) (ID `33666033867`) succeeded on `ded5b7763a6df828ce26521ce177113eadc40124` with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` successful; its PR security job passed explicit commit-range secret scanning and introduced-dependency review. Final general implementation review verdict is **APPROVED** (review ID `5093494653`) and the independent adversarial security review verdict is **SECURITY PASS** (review ID `5093500730`), with no unresolved blocking Critical, High, or Medium finding in P3-02 scope. PR #99 merged into `main` as `1fb53f9b90d4231b88ecd21ca8e17c8b08f18362`. Post-merge `main` quality run [#243](https://github.com/KennethVier/hippocampus/actions/runs/33668615619) (ID `33668615619`) completed successfully on that exact merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` successful. The post-merge push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #242. P3-02 Definition of Done is satisfied: PostgreSQL atomic claiming and two-worker concurrency / explicit `SKIP LOCKED` behavior are green, no new dependency or undocumented architecture deviation was introduced, no blocker remains, and ADR is not required. P3-03 remains `Not Started`; Phase 3 remains unevaluated because the phase gate is owned by P3-18.
- **Notes / blockers:** _None_

## P3-03 — Implement processing dispatcher and stage handlers

- **Workstream:** Processing
- **Priority:** Must
- **Status:** Done
- **Goal:** Make pipeline explicit.
- **Build:** Create dispatcher plus VALIDATE/EXTRACT/STRUCTURE/VISUAL/NORMALIZE/CHUNK handlers.
- **How it works:** Each stage is independent, observable and retryable.
- **Dependencies:** Job claiming
- **Tests / validation:** Unit tests per dispatcher route.
- **Expected result:** Jobs execute correct handler and next stage.
- **Definition of Done:** Handler contract tests pass.
- **Authority:** Documents 21
- **Evidence / link:** P3-03 processing dispatch and successful stage chaining were implemented in PR [#101](https://github.com/KennethVier/hippocampus/pull/101). The final reviewed implementation head `59fb074a8fdcf7ee9c5011b60ec3e1c8c566fa7f` provides a framework-free six-stage dispatcher/handler contract, central `MATERIAL_VALIDATE → MATERIAL_EXTRACT → STRUCTURE_DETECT → VISUAL_EXTRACT → NORMALIZE → CHUNK → EMBED` sequence, fail-closed missing/unsupported/duplicate routing, separate proxy-safe successful-stage completion, and a narrow PostgreSQL lifecycle adapter that atomically changes the matching `RUNNING` job to `COMPLETED` and creates exactly one next Phase 3 `PENDING` job from authoritative row data. `CHUNK` completes while exposing `EMBED` only as next-stage metadata and does not create Phase 4 work. MaterialVersion-backed claim eligibility is owner-qualified before handler execution with `processing_jobs.user_id = materials.user_id`; PostgreSQL regression coverage proves malformed cross-owner work is skipped while valid same-owner work remains claimable. Dispatcher/handler contract tests cover all six routes plus fail-closed, null-version, exception, processing-version, and non-recursive behavior; real PostgreSQL/Testcontainers lifecycle tests cover successful chaining/copying, atomic rollback, bounded concurrent duplicate completion, wrong status, wrong type, and the CHUNK boundary. Exact-final-head PR quality run [#251](https://github.com/KennethVier/hippocampus/actions/runs/33677512735) (ID `33677512735`) succeeded on `59fb074a8fdcf7ee9c5011b60ec3e1c8c566fa7f` with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` successful; its PR security job passed explicit commit-range secret scanning and introduced-dependency review. Final general implementation review verdict is **APPROVED** (review ID `5094816900`) and the independent adversarial security review verdict is **SECURITY PASS** (review ID `5094822456`), with no unresolved blocking Critical, High, or Medium finding in P3-03 scope. PR #101 merged into `main` as `a9de13751077bee5aae797ea7dec2c43d3c6024c`. Post-merge `main` quality run [#252](https://github.com/KennethVier/hippocampus/actions/runs/33680983555) (ID `33680983555`) completed successfully on that exact merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` successful. The post-merge push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #251. P3-03 Definition of Done is satisfied: handler contract/routing and successful durable stage chaining are green, owner isolation is enforced before processing, no production no-op stage handlers or P3-04/P3-15 scope leakage were introduced, no migration/dependency or undocumented architecture deviation exists, no blocker remains, and ADR is not required. P3-04 remains `Not Started`; Phase 3 remains unevaluated because P3-18 owns the phase gate.
- **Notes / blockers:** _None_

## P3-04 — Implement PDF metadata/native text extraction

- **Workstream:** Parsing
- **Priority:** Must
- **Status:** Done
- **Goal:** Read native PDFs in batches.
- **Build:** Use Tika/PDFBox to detect page count, metadata, extract ordered page text without whole-file string.
- **How it works:** Persist bounded batch output.
- **Dependencies:** Object storage + jobs
- **Tests / validation:** Native PDF fixture, 600-page synthetic/fixture memory test.
- **Expected result:** Native PDFs become page/text blocks with progress.
- **Definition of Done:** Fixture output matches expected.
- **Authority:** Documents 21,25
- **Evidence / link:** P3-04 bounded PDF metadata/native-text extraction was implemented in PR [#103](https://github.com/KennethVier/hippocampus/pull/103). The final reviewed implementation head `6f08ce4b0ed3c22285734227f152a935c40186e0` provides the framework-free `ExtractPdfNativeText` capability, authoritative current MaterialVersion source resolution, provider-neutral `BinaryObjectStore` staging to backend-generated temporary files, staged-byte Tika MIME reinspection, PDFBox 3.0.8 file-backed loading, immutable 1-based page/batch contracts, configurable page/batch/native-text resource limits, bounded-writer enforcement during `PDFTextStripper` output, typed fail-closed handling for missing/deleted/non-PDF sources, partial downloads, MIME mismatch, encrypted/corrupt PDFs, page/resource limits, sink failure, and cleanup failure, plus a permanent ArchUnit rule preventing PDF/persistence/inspection/storage adapters from depending upward on application. Deterministic tests cover a five-page native PDF including a blank page/final partial batch and a runtime-generated 601-page PDF consumed incrementally in 19 batches at batch size 32 with a final 25-page batch, without a whole-file byte array, whole-document String, or retained all-page collection. Exact-final-head PR quality run [#267](https://github.com/KennethVier/hippocampus/actions/runs/33741615289) (ID `33741615289`) completed successfully on `6f08ce4b0ed3c22285734227f152a935c40186e0` with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` all successful; its PR security job passed explicit commit-range secret scanning and introduced-dependency review for PDFBox. Final external general implementation review verdict is **APPROVED** (review ID `5102649199`) and the independent adversarial security review verdict is **SECURITY PASS** (review ID `5102660863`), with no unresolved blocking finding in P3-04 scope. PR #103 merged into `main` as `86064e39accd51fd8a24c7c55a8e12b832716621`. Post-merge `main` quality run [#268](https://github.com/KennethVier/hippocampus/actions/runs/33765026056) (ID `33765026056`) completed successfully on that exact merge commit with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` all successful. The post-merge push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #267. P3-04 Definition of Done is satisfied: native fixture output, ordered bounded extraction, the 601-page large-PDF case, resource/failure behavior, provider-neutral staging, architecture direction, and exact-head/post-merge validation are green. External review explicitly approved the P3-04/P3-05 ownership boundary: P3-04 completes the bounded extraction/sink capability, while durable `DocumentNode`/`TextBlock` persistence, page-count persistence in the real extraction flow, and production `MATERIAL_EXTRACT` handler registration remain P3-05-owned. No migration, raw extraction-artifact architecture, OCR/classification/normalization/visual/chunk/progress scope leakage, undocumented architecture deviation, or blocker remains, and ADR is not required. P3-05 remains `Not Started`; Phase 3 remains unevaluated because P3-18 owns the phase gate.
- **Notes / blockers:** _None_

## P3-05 — Create DocumentNode/TextBlock schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist source structure before chunking.
- **Build:** Create document_nodes/text_blocks tables/entities/repos with source order/page/extraction quality.
- **How it works:** Blocks retain hierarchy and provenance.
- **Dependencies:** Extraction
- **Tests / validation:** Migration/repository tests.
- **Expected result:** Normalized source structure is queryable.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 18,21
- **Evidence / link:** P3-05 durable DocumentNode/TextBlock persistence was implemented in PR [#105](https://github.com/KennethVier/hippocampus/pull/105). Final reviewed implementation head `82dc8ec5dbb0e8e229150b424526ab1ed67def64` adds additive Flyway `V10__create_document_structure.sql`, JPA mappings and bounded query repositories for `DocumentNode`/`TextBlock`, lifecycle-qualified JDBC batch/finalization persistence, and the production `MATERIAL_EXTRACT` handler composed through the existing P3-03 dispatcher. Native P3-04 pages persist exactly once as globally ordered `PAGE_TEXT` blocks (`ordinal = page_number`, `extraction_method = NATIVE`, nullable quality), including blank pages; composite foreign keys reject cross-MaterialVersion hierarchy/provenance; exact replay preserves row identity/timestamps; conflicting replay and incomplete/conflicting finalization fail closed; and finalization records only the verified P3-04 `page_count` and DOCUMENT root range. Tests cover migration/schema metadata, hierarchy acyclicity, PostgreSQL constraints, multi-batch atomicity, replay/rollback, lifecycle deletion/concurrency, transaction topology, bounded repository queries, and real PDFBox extraction followed by unchanged P3-03 completion. Exact-final-head PR quality run [#280](https://github.com/KennethVier/hippocampus/actions/runs/34005574101) (ID `34005574101`) succeeded with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` successful; `backend-quality` ran backend tests, architecture tests, migrations, and build, and the PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. External general implementation review verdict is **APPROVED** and independent adversarial security review verdict is **SECURITY PASS**, recorded in review ID `5123815593`, with no unresolved blocking finding in P3-05 scope. PR #105 merged into `main` as `93c3377edd3844ab2a371842a5f6f6afbe1b0d67`. Post-merge `main` quality run [#281](https://github.com/KennethVier/hippocampus/actions/runs/34007721921) (ID `34007721921`) succeeded on that exact merge commit with all required jobs successful; `backend-quality` again passed backend tests, architecture tests, migrations, and build. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #280. The expected queryable durable source-structure behavior and migration/repository-test Definition of Done are satisfied, no current blocker remains, semantic normalization remains P3-13-owned, Phase 3 remains unevaluated because P3-18 owns the phase gate, and no ADR or undocumented architecture deviation is required.
- **Notes / blockers:** _None_

## P3-06 — Classify pages by extraction type

- **Workstream:** Parsing
- **Priority:** Must
- **Status:** Done
- **Goal:** Drive OCR decisions safely.
- **Build:** Classify NATIVE_TEXT/MIXED/IMAGE_ONLY/UNREADABLE using native extraction signals.
- **How it works:** Only pages needing OCR go to OCR port.
- **Dependencies:** PDF extraction
- **Tests / validation:** Mixed/scanned fixture classification tests.
- **Expected result:** Pages route correctly.
- **Definition of Done:** Classification tests pass.
- **Authority:** Documents 21
- **Evidence / link:** Implementation PR [#112](https://github.com/KennethVier/hippocampus/pull/112) delivered deterministic `NATIVE_TEXT` / `MIXED` / `IMAGE_ONLY` / `UNREADABLE` page classification in the bounded PDF extraction stream. The final reviewed implementation head `0197796d464700d51bf85bdcb27dbf1960a0d016` uses provider-neutral classification with Unicode-aware meaningful-text handling and PDFBox-local painted-image inspection without page rendering, image extraction, image persistence, OCR implementation, or schema changes. Deterministic coverage includes native/blank pages, mixed and scanned/image-only pages, tiny incidental text, Unicode separator/noise boundaries, direct/multiple/nested-form/inline painted images, unused resources, and the existing 601-page bounded extraction regression. Exact-head PR quality run [#285](https://github.com/KennethVier/hippocampus/actions/runs/34011544388) (ID `34011544388`) succeeded, including `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate`; the PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. External general implementation review verdict is **APPROVED** and independent adversarial security review verdict is **SECURITY PASS**, recorded in review ID `5124229842`, with no unresolved blocking Critical, High, or Medium finding in P3-06 scope. PR #112 merged into `main` as `cd6f4d94312a118fa9c387353f84a6f8882f949d`. Post-merge `main` quality run [#286](https://github.com/KennethVier/hippocampus/actions/runs/34013104976) (ID `34013104976`) succeeded on that exact merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #285. P3-06 expected four-state page classification behavior and mixed/scanned classification Definition of Done are satisfied. No OCR/P3-07 implementation, migration, new dependency, undocumented architecture deviation, ADR requirement, or current blocker remains. P3-07 remains `Not Started`, and Phase 3 remains unevaluated because P3-18 owns the Phase 3 gate.
- **Notes / blockers:** _None_

## P3-07 — Create OCR port and initial implementation

- **Workstream:** OCR
- **Priority:** Must
- **Status:** Done
- **Goal:** Support scanned pages without coupling pipeline.
- **Build:** Define OcrPort/OcrResult and select practical initial implementation for local/pilot; persist method/quality.
- **How it works:** OCR uncertainty remains metadata.
- **Dependencies:** Page classification
- **Tests / validation:** Strong/poor/no-text fixture tests.
- **Expected result:** Scanned pages yield text or explicit limitation.
- **Definition of Done:** Adapter tests pass; engine documented.
- **Authority:** Documents 21,27
- **Evidence / link:** Implementation PR [#114](https://github.com/KennethVier/hippocampus/pull/114) delivered the provider-neutral `OcrPort`, defensive bounded `OcrInput`, explicit recognized/no-usable-text `OcrResult`, OCR method/quality persistence and replay/finalization, conservative `IMAGE_ONLY`-only OCR routing, bounded grayscale PDFBox rasterization, and a local Tesseract CLI adapter using fixed `stdin stdout -l eng tsv` arguments. Final reviewed implementation head `529a24931cdb42021cf289e3354cf76e054ab39e` includes the final render-boundary resource-safety correction: authoritative source-image dimension, per-image-pixel, and page-pixel limits are enforced at PDFBox `PageDrawer.drawImage(PDImage)` before image decoding/delegation, with checked aggregate unique-image accounting and recursive hard/soft-mask validation covering normal page content, forms/nested forms, tiling patterns, and annotation appearance streams while retaining renderer subsampling, UserUnit-safe canvas preflight, encoded PNG limits, Tesseract I/O/text/TSV limits, timeout/forced termination, constrained subprocess environment, one-page-at-a-time processing, and page-resource cleanup. The documented Ubuntu runtime is Tesseract `5.3.4-1build5` (`tesseract 5.3.4`), `libtesseract5 5.3.4-1build5`, and `tesseract-ocr-eng 1:4.1.0-2`; `eng` availability and non-skipped real-engine strong/degraded/no-text behavior were validated. Exact-head PR quality run [#291](https://github.com/KennethVier/hippocampus/actions/runs/34038178527) (ID `34038178527`) succeeded with `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, and `phase2-gate` successful; `backend-quality` ran backend tests, architecture tests, PostgreSQL/Testcontainers migrations/integration tests, real Tesseract validation, and the build. External general implementation review verdict is **APPROVED FOR COMMIT AND PR PUBLICATION**, recorded in review ID `5125590505`, and independent adversarial security review verdict is **SECURITY PASS**, recorded in review ID `5125593913`, with no unresolved blocking Critical, High, or Medium finding in P3-07 scope. PR #114 merged into `main` as `285ecbb91973f4ae5db98d3916e9383a7ff03aba`. Post-merge `main` quality run [#292](https://github.com/KennethVier/hippocampus/actions/runs/34039408980) (ID `34039408980`) succeeded on that exact merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` all successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #291. P3-07 expected scanned-page OCR or explicit-limitation behavior and adapter/engine-documentation Definition of Done are satisfied. No migration, P3-08+, P3-10 visual extraction, P3-15 recovery, cloud OCR, deployment scope, ADR requirement, undocumented architecture deviation, or current blocker remains. Phase 3 remains unevaluated because P3-18 owns the Phase 3 gate.
- **Notes / blockers:** _None_

## P3-08 — Implement structure detection heuristics

- **Workstream:** Parsing
- **Priority:** Must
- **Status:** Done
- **Goal:** Recover chapters/sections cheaply before AI.
- **Build:** Use bookmarks/TOC/font/layout/numbering/repeated patterns to create DocumentNodes.
- **How it works:** Native signals first; AI not required for obvious structure.
- **Dependencies:** Text blocks
- **Tests / validation:** Golden structure fixtures.
- **Expected result:** Known headings/sections detected with source order.
- **Definition of Done:** Fixture hierarchy matches expected tolerance.
- **Authority:** Documents 21
- **Evidence / link:** Implementation PR [#116](https://github.com/KennethVier/hippocampus/pull/116) delivered deterministic P3-08 structure detection from durable `PAGE_TEXT` evidence plus a provider-neutral, PDFBox-backed supplementary inspection boundary. The implementation uses bounded bookmark/outline destinations, TOC corroboration, conservative font-weight/prominence and relative layout/spacing, numbering, and repeated positional-region signals; emits only `CHAPTER`/`SECTION`/`SUBSECTION` nodes with `NATIVE`/`HEURISTIC` provenance and `HIGH`/`MEDIUM`/`LOW` confidence; preserves the `DOCUMENT` root and `PAGE_TEXT` rows; and performs exact semantic replay or fail-closed conflict detection with atomic JDBC persistence in a separate short `@Transactional` application bean. PDF download, MIME reinspection, PDFBox parsing, page-local layout analysis, OCR uncertainty handling, and deterministic hierarchy calculation remain outside the write transaction. Resource ceilings cover page/batch size, outline count/depth/title/destination/cycles, text positions, aggregate retained native text per page, layout lines, candidates, and detected nodes; the synthetic 601-page fixture completed in batches no larger than 32. Final corrections deduplicate repeated header/footer signatures once per physical page, make native-outline/body confirmation confidence OCR-quality aware, lock the Material lifecycle row with the MaterialVersion and `DOCUMENT` root before detected-structure writes, and make structure auto-configuration back off when required `PdfExtractionProperties` are unavailable; a regression test covers that no-JDBC/property-missing context. The exact reviewed P3-08 implementation head `048f199e5aade052f9e66c6f465c835593466fc9` passed PR quality run [#306](https://github.com/KennethVier/hippocampus/actions/runs/34125361034) (ID `34125361034`) with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` successful, including backend tests, architecture tests, PostgreSQL/Testcontainers migrations/integration tests, real Tesseract validation, and build. General implementation review is **APPROVED** and independent adversarial security review is **SECURITY PASS** for P3-08 scope, with no unresolved blocking Critical, High, or Medium finding; final completion review is recorded on PR #116 in comment ID `5571322476`. The final PR head `58155cf37c8c9702521385ce35844efab9365592` differs from the reviewed P3-08 head only by upstream agent/governance documentation files and contains no subsequent P3-08 implementation/configuration/test change. PR #116 merged into `main` as `5a6cb44dc2ae4609c3a87d224e8476ebd53c1617`. Post-merge `main` quality run [#308](https://github.com/KennethVier/hippocampus/actions/runs/34126698488) (ID `34126698488`) succeeded on that exact merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` all successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review passed on PR run #306. P3-08 expected known-heading/section detection with source order and fixture-hierarchy Definition of Done are satisfied. No P3-09+ implementation, new dependency, migration, ADR requirement, undocumented architecture deviation, or current blocker remains. Phase 3 remains unevaluated because P3-18 owns the Phase 3 gate.
- **Notes / blockers:** _None_

## P3-09 — Implement bounded AI-assisted structure fallback

- **Workstream:** AI/Ingestion
- **Priority:** Should
- **Status:** Done
- **Goal:** Use AI only for ambiguous hierarchy.
- **Build:** Create typed structure-detection AI task for unresolved segments with strict structured output/versioning.
- **How it works:** Only ambiguous sampled content is sent; output labeled AI_ASSISTED.
- **Dependencies:** P5 AI provider normally later; create interface/stub now and enable after P5
- **Tests / validation:** Mock contract tests now; live enablement deferred.
- **Expected result:** Pipeline can defer ambiguous structure without blocking deterministic extraction.
- **Definition of Done:** Stub boundary complete; no premature provider coupling.
- **Authority:** Documents 10,21
- **Evidence / link:** P3-09 bounded AI-assisted structure fallback was implemented in PR [#120](https://github.com/KennethVier/hippocampus/pull/120). The reviewed implementation head `d8f0b12ba3466d47712ec6ab318862369c620a0f` adds `StructureFallbackPolicy`, the provider-neutral `StructureFallback` port, bounded `StructureFallbackRequest`, versioned `StructureFallbackResponse`, `StructureFallbackValidator`, `ApplyStructureFallback`, and production `UnavailableStructureFallback`. The application invokes optional assistance after deterministic structure detection and before transactional persistence. Only LOW-confidence deterministic nodes are eligible, with at most eight attempts per document; HIGH/MEDIUM deterministic nodes and an empty detected hierarchy do not trigger assistance. Each request contains at most three contiguous local PAGE_TEXT pages around the ambiguous heading, with at most 2,000 characters per page. Contract `materials.structure-fallback.v1`, prompt `materials.structure-fallback.prompt.v1`, and response schema `materials.structure-fallback.response.v1` are explicit and versioned without introducing the Phase-5 Prompt Registry. Returned assistance is treated as untrusted: response versions, grounded heading text, page identity, node type, hierarchy compatibility, and duplicate conflicts are validated before conversion. Accepted recovery retains application-owned parent links, source order, page ranges, LOW confidence, and `AI_ASSISTED` provenance; unrelated deterministic nodes remain unchanged. Missing, unavailable, failed, timeout-like, malformed, version-mismatched, ungrounded, or otherwise invalid assistance preserves the deterministic P3-08 result and does not block durable structure extraction. Phase-3 production wiring uses `UnavailableStructureFallback`; no Gemini/Ollama adapter, AIProvider/ProviderRouter, Spring AI/provider SDK, Prompt Registry, real external call, new dependency, migration, frontend, RAG/embedding, or P3-10+ capability was introduced. Focused validation `mvn -B -ntp "-Dtest=*Structure*Tests,HippocampusArchitectureTests" test` passed 71 tests (62 structure and 9 architecture) with zero failures/errors/skips. Authoritative PR quality run [#311](https://github.com/KennethVier/hippocampus/actions/runs/34134322955) (ID `34134322955`) succeeded on the reviewed implementation head with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` successful. The Linux `backend-quality` job installed the validated OCR runtime and successfully ran backend tests, architecture tests, PostgreSQL/Testcontainers migrations/integration tests, real Tesseract validation, and the backend build, supplying the authoritative full validation that the earlier Windows-local run could not provide. External general implementation review verdict is **APPROVED** with no unresolved implementation blocker. Independent adversarial security review verdict is **SECURITY PASS**, recorded in PR review ID `5133499316`, with no unresolved blocking Critical, High, or Medium finding in P3-09 scope. PR #120 merged into `main` as `a96dc14cd61a043eda92298d5c3378f013622111`. Post-merge `main` quality run [#313](https://github.com/KennethVier/hippocampus/actions/runs/34139756983) (ID `34139756983`) succeeded on that exact merge commit with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` successful. The push-run introduced-dependency-review step was skipped and is not counted as passed; the applicable introduced-dependency review already passed on PR run #311. The Expected Result and Definition of Done are satisfied: the stub boundary is complete, deterministic extraction remains non-blocking when optional AI assistance is unavailable or invalid, and no premature provider coupling exists. Live provider enablement remains intentionally deferred to P5 and requires a fresh independent security review when activated. No ADR or undocumented architecture deviation is required, and no current blocker remains.
- **Notes / blockers:** _None_

## P3-10 — Extract embedded/source visuals

- **Workstream:** Visuals
- **Priority:** Must
- **Status:** Done
- **Goal:** Preserve anatomy/medical figures as first-class assets.
- **Build:** Extract images per page, store binary in object store, persist visual metadata/content hash.
- **How it works:** Original image bytes retained with page/hierarchy.
- **Dependencies:** PDF extraction + object store
- **Tests / validation:** Mixed PDF fixture expected visual count/page/hash.
- **Expected result:** Visuals survive extraction and retry without duplicates.
- **Definition of Done:** Visual fixture tests pass.
- **Authority:** Documents 18,21
- **Evidence / link:** P3-10 was implemented in PR [#122](https://github.com/KennethVier/hippocampus/pull/122). The implementation adds the provider-neutral `PdfVisualExtractor` boundary and a real PDFBox adapter that walks actually painted page content one physical page at a time, including inline images and nested forms, while excluding unused resources and stencil masks as first-class assets. Exact standalone JPEG/JPX bytes are retained when safely available; other painted images are losslessly encoded as PNG. The application hashes the exact stored bytes with SHA-256, writes deterministic private-object keys under `materials/{materialVersionId}/visuals/{pageNumber}/{contentHash}.{suffix}`, deduplicates repeated same-page visual output, preserves occurrences across pages, and associates each asset with the deepest applicable same-version `DocumentNode` or the `DOCUMENT` root. Object-store and PDF-processing work remain outside the metadata transaction; `JdbcVisualAssetPersistence` performs a separate short fail-closed transaction with exact-replay convergence. Flyway `V11__create_visual_assets.sql` creates `visual_assets` with MaterialVersion ownership, same-version composite DocumentNode foreign-key enforcement, positive page/dimension constraints, controlled visual/interpretation vocabularies, unique storage keys, page/hash retry uniqueness, and supporting page lookup indexing. The real `VISUAL_EXTRACT` handler is registered without changing the existing `VISUAL_EXTRACT -> NORMALIZE` processing sequence. Initial focused validation passed 47 tests with zero failures/errors/skips, covering mixed visual fixtures, exact hashes and JPEG retention, inline/nested forms, unused resources, zero visuals, same-page and cross-page identity, extraction limits, hierarchy selection, unavailable/deleted source handling, transaction topology, replay/conflict behavior, migration constraints, stage-handler registration, sequencing, and architecture. A broader Windows-compatible validation run passed 436 tests with zero failures/errors and four intentional skips. A local Windows `mvn -B -ntp clean verify` attempt ran 464 tests but did not pass because five pre-existing PDF/OCR test classes depend on Unix paths, shell executables, Tesseract availability, or LF-only PDFBox text output; this remains accurately recorded as a Windows environment/platform limitation and is not reclassified as a pass. Initial external general implementation review at head `e45ff73ea420be69f23193ca77242de4781be3c7` identified two corrective issues: distinct painted source images with identical output could consume expensive extraction work before image/encoded-byte resource accounting, and exact P3-10 replay incorrectly treated downstream enrichment fields as extraction-owned metadata. Commit `c127e92034d62a92b045f0816e1a8f6e30a311f0` corrected both findings: each distinct painted source-image candidate is now charged against page/document image limits immediately after object-identity deduplication and produced encoded bytes are charged before content-hash deduplication; exact replay now verifies only extraction-owned page/hash identity, DocumentNode, storage key, and dimensions while preserving downstream caption, nearby-text, visual-type, and interpretation-status enrichment. Correction-focused validation passed 25 tests with zero failures/errors/skips, including identical-content distinct-XObject resource-limit coverage and enriched-row retry preservation. External general implementation re-review verdict is **APPROVED** with no unresolved implementation blocker. Authoritative PR quality run [#317](https://github.com/KennethVier/hippocampus/actions/runs/34150940193) (ID `34150940193`) succeeded on the exact final reviewed head `c127e92034d62a92b045f0816e1a8f6e30a311f0`, with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` all successful; the PR `security` job also successfully completed explicit commit-range secret scanning and introduced-dependency review. Independent adversarial security review verdict is **SECURITY PASS**, recorded in PR review [#5136971125](https://github.com/KennethVier/hippocampus/pull/122#pullrequestreview-5136971125), with no unresolved blocking Critical, High, or Medium security finding in the reviewed P3-10 PDF visual-extraction, private-storage, and persistence surface. PR #122 merged into `main` as `aa93f58618181a3790e96f120ab964493f19abdd`. The Expected Result and Definition of Done are satisfied: source visuals are preserved as private first-class assets with physical-page and hierarchy provenance, exact stored-byte hashes, bounded processing, deterministic storage identity, and retry behavior that does not create duplicate durable assets or overwrite downstream enrichment. No new dependency, provider SDK, AI/vision integration, caption inference, visual interpretation, OCR/rendered-page fallback, sequencing change, frontend/RAG work, P3-11+ capability, ADR requirement, or undocumented architecture deviation was introduced. No current blocker remains.
- **Notes / blockers:** _None_

## P3-11 — Associate captions and nearby text

- **Workstream:** Visuals
- **Priority:** Must
- **Status:** Done
- **Goal:** Preserve visual context for later RAG.
- **Build:** Detect caption proximity/figure labels and create associations to blocks/nodes.
- **How it works:** Uncertain association remains limited rather than fabricated.
- **Dependencies:** Visual extraction + TextBlocks
- **Tests / validation:** Figure/caption golden fixtures.
- **Expected result:** Correct caption/nearby text attached.
- **Definition of Done:** Association tests pass.
- **Authority:** Documents 21
- **Evidence / link:** P3-11 was implemented in PR [#124](https://github.com/KennethVier/hippocampus/pull/124). The implementation extends the existing `VISUAL_EXTRACT` handler so persisted P3-10 visuals are followed by deterministic visual-context association before the unchanged `NORMALIZE` transition. Association uses existing same-version `VisualAsset`, `DocumentNode`, and `PAGE_TEXT` evidence and intentionally remains conservative because persisted visual/text geometry is not available. Confident association requires exactly one visual and one trustworthy numbered `Figure`/`Fig.` caption candidate on the physical page. Number-only labels may use one bounded continuation line, while inline captions require an explicit period, colon, hyphen, en dash, or em dash; ordinary body-reference prose such as `Figure 4 shows ...` remains unresolved. Native page text and only strong-quality OCR are eligible for confident association; limited/poor OCR, multiple visuals, multiple caption candidates, absent captions, malformed/oversized evidence, and other ambiguous states remain unresolved rather than fabricated. Caption output is bounded to two lines / 300 characters and nearby explanatory context to three lines / 600 characters. The application validates visual and DocumentNode MaterialVersion provenance, groups visual metadata by page, loads and evaluates only one visual-bearing page's text at a time, and discards that page content before continuing so document-scale text is not accumulated. Durable enrichment is written through the short transactional `PersistVisualContext` boundary; the JDBC adapter re-reads and locks only the target visual row, verifies material-version/node/page provenance, fills only NULL `caption` and `nearby_text` fields, preserves existing/manual enrichment, creates no visual assets, and does not modify storage identity, content hash, page provenance, dimensions, visual type, or interpretation status. No migration, dependency, new processing stage, AI/provider integration, geometry extraction, table handling, RAG/chunk/embedding work, frontend behavior, or later tracker capability was introduced. Initial focused implementation validation passed 48 tests with zero failures/errors/skips. External general implementation review of initial head `c3b2823a079e29a0592578b821ce0b4f568aa702` identified three issues: OCR extraction quality was not considered; document-wide `PAGE_TEXT` accumulation and transaction/locking behavior were not sufficiently bounded; and the figure-caption grammar could treat body-reference prose as a caption. Commit `3682c46742a74c0113ab7af6be1ff5f0c11f39b0` corrected OCR evidence handling and introduced page-bounded processing with target-row transactional persistence. Commit `76fa7b7073f2008df7078281fb4cfedcc6bed0ac` tightened caption grammar so inline text requires an explicit delimiter and added body-reference regressions. Correction-focused validation passed 17 tests after the first correction and 23 tests after the final grammar correction, each with zero failures/errors/skips. External general implementation re-review verdict on final head `76fa7b7073f2008df7078281fb4cfedcc6bed0ac` is **APPROVED** with no unresolved implementation blocker. Authoritative PR quality run [#323](https://github.com/KennethVier/hippocampus/actions/runs/34189489276) (ID `34189489276`) succeeded on the exact final reviewed head, with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` successful. Independent adversarial security review verdict is **SECURITY PASS**, recorded on PR #124 as review ID `5137809615`, with 0 Critical, 0 High, and 0 Medium findings and no unresolved blocking security issue in the reviewed P3-11 visual-context association and persistence surface. PR #124 merged into `main` as `a4d1272eb0cbe78affa9f4c943f1f50596e2f93e`. The Expected Result and Definition of Done are satisfied: trustworthy caption and bounded nearby-text context are attached when evidence is unambiguous, uncertain evidence remains unresolved, retry preserves existing enrichment, processing remains page-bounded and fail-closed, and the existing `VISUAL_EXTRACT -> NORMALIZE` processing sequence is unchanged. No ADR or undocumented architecture deviation is required. No current blocker remains.
- **Notes / blockers:** _None_

## P3-12 — Implement safe table text handling

- **Workstream:** Tables
- **Priority:** Should
- **Status:** Done
- **Goal:** Keep common medical tables semantically useful.
- **Build:** Detect basic table-like layouts; preserve row/column text when reliable; fallback to visual/limited text otherwise.
- **How it works:** Reliable native PDF table layouts preserve row/column semantics as `TABLE_TEXT`; uncertain or complex layouts preserve bounded source-order evidence with limited quality rather than fabricated cell relationships.
- **Dependencies:** TextBlocks + PDF extraction + DocumentNodes
- **Tests / validation:** Simple, multi-column, complex/failure, OCR, replay, provenance, resource-limit, and false-positive table fixtures.
- **Expected result:** Reliable tables searchable; uncertain tables marked limited.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 21
- **Evidence / link:** P3-12 was implemented in PR [#126](https://github.com/KennethVier/hippocampus/pull/126). The existing durable processing sequence remains `MATERIAL_VALIDATE -> MATERIAL_EXTRACT -> STRUCTURE_DETECT -> VISUAL_EXTRACT -> NORMALIZE -> CHUNK -> EMBED`; inside `VISUAL_EXTRACT`, table extraction executes after P3-10 visual extraction and P3-11 visual-context association and before the unchanged `NORMALIZE` transition. P3-12 uses the existing `text_blocks` persistence model and `TextBlockType.TABLE_TEXT`; no migration, table/cell aggregate, new processing stage, dependency, AI/provider integration, normalization, chunking, embedding, RAG, or frontend behavior was introduced. Reliable native PDF table layouts may contain two or more columns and rows; conservative borderless `STRONG` confidence requires at least three consistent rows, stable anchors, compact table-like cells, and no overlapping, rotated, columnar-prose, or side-by-side ambiguity. Strong native tables serialize deterministically with TAB-separated columns and LF-separated rows while preserving source medical notation. Credible but structurally uncertain native layouts remain `LIMITED` and preserve source-order text without invented TAB relationships. Two-column and three-column textbook prose regressions prevent ordinary columnar content from being promoted to tables, and side-by-side/rotated/overlapping layouts cannot establish fabricated STRONG table relationships. OCR table handling does not infer structure from whitespace or OCR geometry; only repeated explicit TAB or pipe evidence already present in durable PAGE_TEXT may produce table evidence. STRONG/LIMITED OCR evidence becomes `TABLE_TEXT / LIMITED`, POOR evidence remains POOR, quality is never upgraded, and invalid PAGE_TEXT method/quality combinations fail closed. Multiple table occurrences remain distinct, cross-page segments are never stitched, and deterministic TABLE_TEXT ordinals use `pageCount + globalTableSourceOrder`, leaving existing PAGE_TEXT ordinals untouched. A reusable `DocumentNodePageLocator` preserves the deepest containing same-MaterialVersion node with document-root fallback and fails closed for duplicate nodes, missing/duplicate roots, cycles, missing parents, or cross-version hierarchy state. JDBC persistence independently verifies MaterialVersion eligibility, table ordinal/page boundaries, exact extraction method/quality, same-version DocumentNode identity, and that the durable DocumentNode page interval actually contains the TABLE_TEXT physical page. Persistence is parameterized, exact replay is a no-op preserving durable row identity, partial replay converges without duplicates, conflicting durable content/provenance fails closed, and finalization verifies the exact owned TABLE_TEXT count and ordinal range including the zero-table case. P3-04 extraction finalization was narrowly corrected to verify only `PAGE_TEXT` rows it owns, and regression coverage proves MATERIAL_EXTRACT replay succeeds after downstream TABLE_TEXT exists while preserving those rows unchanged. PDF/object-store work, temporary-file handling, PDFBox parsing, and page-geometry analysis execute outside database transactions; each durable table write and final verification uses a short transactional application boundary. Native table extraction is page-bounded and discards transient page geometry before advancing. Configured resource limits bound pages, native page characters, text positions, layout rows, rows/table, columns/table, tables/page, tables/document, and table output characters while structures are constructed rather than only after allocation. OCR delimiter scanning similarly enforces row/column/table/text budgets incrementally. Malformed, non-finite, rotated, overlapping, and off-crop-box geometry cannot establish confident table semantics. Initial focused implementation validation passed 44 tests with zero failures, errors, or skips. External general implementation review of initial head `050891565ca65c8f46a2e295566e4e82b717c432` identified four correction areas: (1) a three-column shortcut missed reliable two-column tables and insufficiently guarded columnar prose/side-by-side layouts; (2) several table resource and malformed-geometry budgets were enforced too late; (3) durable DocumentNode validation did not prove node/page containment; and (4) extractor page-count protocol and invalid PAGE_TEXT quality combinations were not fully fail-closed. Corrective commit `8b49a130ff53a6d227fbbae7a76debbc59fe2863` resolved all four findings. Correction-focused validation passed 52 tests with zero failures, errors, or skips, including `HippocampusArchitectureTests`, and `git diff --check` passed. External general implementation re-review of final head `7030527f6fb05cadebe7b19af928afaae69c0c2a` is **APPROVED** with no unresolved implementation blocker. Authoritative PR quality run [#328](https://github.com/KennethVier/hippocampus/actions/runs/34201772352) succeeded on that exact final head; backend-quality completed tests, architecture tests, migrations, and build successfully, and frontend-quality, auth-e2e, security scan, phase1-gate, and phase2-gate also succeeded. Independent adversarial security review verdict is **SECURITY PASS**, recorded on PR #126 as review ID `5139090396`, with 0 Critical, 0 High, and 0 Medium findings and no manual security review requirement for the reviewed P3-12 table-extraction/persistence surface. The security review covered owner-qualified processing, private object-storage boundaries, logical object-key/path safety, malicious PDF/resource exhaustion, incremental geometry/OCR parsing, transaction scope, SQL parameterization, same-version/node/page provenance, retry conflicts, temporary-file handling, and untrusted extracted text remaining inert data. PR #126 merged into `main` as `9ebc79b141d3466e2d5b3af6a5b1e338a8f64de2`. The Expected Result and Definition of Done are satisfied: trustworthy table structure is retained as searchable TABLE_TEXT when evidence is reliable; uncertain table evidence remains quality-limited without fabricated cell relations; extraction is page-bounded, retry-safe, provenance-checked, and resource-bounded; and the existing `VISUAL_EXTRACT -> NORMALIZE` processing sequence remains unchanged. No ADR or undocumented architectural deviation is required. No current blocker remains.
- **Notes / blockers:** _None_

## P3-13 — Normalize extraction safely

- **Workstream:** Normalization
- **Priority:** Must
- **Status:** Done
- **Goal:** Remove noise without damaging medical notation.
- **Build:** Handle repeated headers/footers, line wraps/hyphenation conservatively; preserve Na+, Ca2+, β1, C5-T1 etc.
- **How it works:** Normalization keeps original provenance.
- **Dependencies:** TextBlocks
- **Tests / validation:** Golden medical-symbol tests.
- **Expected result:** Searchable text improves without term corruption.
- **Definition of Done:** Normalization regression suite passes.
- **Authority:** Documents 21
- **Evidence / link:** P3-13 was implemented in PR [#128](https://github.com/KennethVier/hippocampus/pull/128) at final reviewed head `d418fd52a4f96a3a038321fd97e3d154ffddf561` and merged into `main` as `6a15aef2b56561309893b7af7dd559e01e735129`. Accepted ADR-0004 and additive V12 preserve immutable raw extraction evidence in `content` and add nullable derived `normalized_content`. Native PAGE_TEXT normalization is deterministic and conservative, preserving medical notation while handling repeated page noise and high-confidence line-wrap/dehyphenation; OCR evidence is not lexically upgraded, blank PAGE_TEXT normalizes to `""`, and TABLE_TEXT is exact pass-through preserving TAB/LF. Bounded two-pass processing retains at most 32 candidate signatures, avoids whole-document source accumulation, and reuses existing typed native/OCR/table character limits. Persistence/finalization use short transactions, parameterized SQL, current Material/MaterialVersion eligibility locks, exact source-row provenance and same-version DocumentNode/page-containment checks, exact retry no-op, partial convergence, and fail-closed conflicts; finalization independently validates PAGE_TEXT/TABLE_TEXT durable state including zero tables. Real PostgreSQL regressions prove P3-04 PAGE_TEXT replay and P3-12 TABLE_TEXT replay preserve `normalized_content`, complete source identity/provenance, and table TAB/LF content. Complete focused validation passed 116 tests with 0 failures, 0 errors, 0 skips and BUILD SUCCESS; `git diff --check` passed. External general implementation review verdict is **APPROVED** with no unresolved implementation blocker. Independent adversarial security review verdict is **SECURITY PASS**, recorded on PR #128 as review ID `5145034401`, with 0 Critical, 0 High, and 0 Medium blocking findings and no manual security review requirement for this scoped P3-13 change. Authoritative exact-head PR quality run [#336](https://github.com/KennethVier/hippocampus/actions/runs/34256472952) (ID `34256472952`) succeeded on `d418fd52a4f96a3a038321fd97e3d154ffddf561`, with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` successful. Successful NORMALIZE advances to CHUNK without implementing P3-14. The Expected Result and Definition of Done are satisfied, no undocumented architecture deviation is known, and no current blocker remains. P3-14 remains Not Started and Phase 3 remains unevaluated because P3-18 owns the phase gate.
- **Notes / blockers:** _None_

## P3-14 — Implement hierarchy-aware chunker

- **Workstream:** Chunking
- **Priority:** Must
- **Status:** Done
- **Goal:** Create retrieval units from coherent source sections.
- **Build:** Chunk ordered blocks by semantic/document boundaries, token budget and conservative overlap; store heading path/page range/version.
- **How it works:** Chunks are not topics.
- **Dependencies:** Normalized blocks
- **Tests / validation:** Golden chunk fixtures; max-token and boundary tests.
- **Expected result:** Chunks are coherent, traceable and bounded.
- **Definition of Done:** Chunking tests pass.
- **Authority:** Documents 13,18,21
- **Evidence / link:** P3-14 hierarchy-aware chunking was implemented in PR [#131](https://github.com/KennethVier/hippocampus/pull/131), final reviewed head `d40290a826017460450979a6edf552b2534c8da0`, and merged into `main` as `14408c5a4c834701a7d2a7d3da630cf67d3e19e7`. Accepted ADR-0005 (PR #130) governs exact chunk-source provenance and deterministic `CHUNKER_V1` replay identity; the implementation uses the frozen UUIDv5 namespace `bc9da86d-4f4f-5f4f-9f59-8cc72e70b86a`. V13 adds durable chunks, exact ordered `chunk_text_block_links`, and visual links; chunking is hierarchy/method/content-type aware, bounded by configured target/hard-token and conservative overlap policy, consumes normalized PAGE_TEXT/TABLE_TEXT only, preserves exact primary-page visual provenance, and uses bounded page/persistence batches including the 601-page regression. PostgreSQL/Testcontainers coverage verifies deterministic replay and created-at preservation, compatible convergence, complete source-snapshot revalidation, source-position/overlap conflicts, exact-primary-page visual provenance, independent finalization including semantic-empty zero chunks, configured hard-token limits, and transaction rollback. External general implementation review verdict: **APPROVED**. Independent adversarial security review verdict: **SECURITY PASS**, with 0 Critical, 0 High, and 0 Medium findings on the exact final head. Authoritative exact-head quality run [#346](https://github.com/KennethVier/hippocampus/actions/runs/34360554903) (ID `34360554903`) succeeded on `d40290a826017460450979a6edf552b2534c8da0`; the complete merge candidate passed the required GitHub Actions validation. The Expected Result and Definition of Done are satisfied, no current blocker or undocumented architecture deviation remains, P3-15 remains Not Started, and Phase 3 remains unevaluated because P3-18 owns the phase gate.
- **Notes / blockers:** _None_

## P3-15 — Implement progress/heartbeat/retry

- **Workstream:** Processing
- **Priority:** Must
- **Status:** Done
- **Goal:** Make long processing recoverable.
- **Build:** Update page/chunk progress and last heartbeat; classify transient/fatal/partial failures; bounded retries/backoff.
- **How it works:** Restart resumes from durable intermediate state.
- **Dependencies:** All handlers
- **Tests / validation:** Simulated timeout/provider/storage failures; restart test.
- **Expected result:** Jobs recover without duplicating output.
- **Definition of Done:** Recovery suite passes.
- **Authority:** Documents 21,24,25
- **Evidence / link:** P3-15 processing recovery was implemented in PR [#133](https://github.com/KennethVier/hippocampus/pull/133) at final reviewed head `ba5daa37ab23d22b9e400321684d5c65da826ca5` and merged into `main` as `983e9354aef9ad2341df95ac00166d9e2c44f645`. The implementation adds PostgreSQL-authoritative claim/reclaim, heartbeat, current/total progress, worker+attempt fencing for execution mutations and successful stage completion, bounded retry/backoff, safe typed transient/fatal failure classification, stale final-attempt terminalization, restart discovery, and lock-skipping exhausted cleanup without weakening FIFO claim semantics. Recovery coverage proves due retries, strict stale detection, legacy NULL-heartbeat recovery, final-attempt exhaustion, concurrent lock-skipping cleanup, stale-worker fencing, replayed lower progress, restart persistence, recovery-enabled executor ownership-loss/failure handling, and a full transient-storage-failure → RETRY → reclaim → replay → completion lifecycle with exactly one durable output and no duplicate downstream stage. Authoritative exact-head quality run [#353](https://github.com/KennethVier/hippocampus/actions/runs/34426434858) (ID `34426434858`) succeeded on `ba5daa37ab23d22b9e400321684d5c65da826ca5`; `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` all succeeded, and the PR `security` job completed explicit commit-range secret scanning and introduced-dependency review successfully. External general implementation review verdict: **APPROVED** with no unresolved implementation, architecture, concurrency, scope, or test blocker. Independent adversarial security review verdict: **SECURITY PASS** with 0 Critical, 0 High, and 0 Medium findings in the reviewed recovery surface; one LOW non-blocking hardening item remains to reject or preserve sub-second recovery durations before `Duration.toSeconds()` conversion. The Expected Result and Definition of Done are satisfied, no current blocker or undocumented architecture deviation remains, no ADR is required, and Phase 3 remains unevaluated because P3-18 owns the phase gate.
- **Notes / blockers:** Partial outcomes in P3-15 remain represented by the existing durable artifact-level quality/limitation metadata permitted by Document 21; they are not throwable job failures and no generic `PARTIAL` processing-job status is introduced. P3-16 remains responsible for deriving Material/MaterialVersion `READY`/`PARTIALLY_READY`/`FAILED` capability state. Initial `MATERIAL_VALIDATE` enqueue remains separately owned. Security hardening follow-up: sub-second recovery durations currently truncate through `Duration.toSeconds()`; defaults are safely above one second and this was assessed LOW/non-blocking.

## P3-16 — Implement material READY/PARTIALLY_READY/FAILED derivation

- **Workstream:** Processing
- **Priority:** Must
- **Status:** Done
- **Goal:** Expose meaningful capability state.
- **Build:** Derive overall material/version state from required stage results and limitations.
- **How it works:** READY only after required source structure/chunks/index prerequisites; partial preserves limitations.
- **Dependencies:** Pipeline state
- **Tests / validation:** State matrix tests.
- **Expected result:** Frontend status accurately represents usable capability.
- **Definition of Done:** All matrix cases pass.
- **Authority:** Documents 21
- **Evidence / link:** PR #135 merged into `main` as merge commit `27b546b` after external general implementation review was **APPROVED** and the independent adversarial security review verdict was **SECURITY PASS** for the changed surface. The exact-head quality run for the final merged commit passed, and the merged implementation preserves the identity-safe readiness policy fix across the repository snapshot and runtime derivation path. Local P3-16 evidence remains the focused validation on `MaterialReadinessTests` and `MaterialReadinessIntegrationTests` under the Windows-safe OCR configuration: `Tests run: 62, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. The full repository `clean verify` still reports unchanged Windows-incompatible OCR/PDF failures outside the P3-16 scope, but they are not part of the merged P3-16 completion and no later-phase activation/indexing or P3-17/P3-18/P4 work was introduced.
- **Notes / blockers:** No P3-17, P3-18, or Phase 4 work was pulled forward. CHUNK completion remains `PROCESSING` until real Phase 4 index readiness exists. ADR remains **ADR NOT REQUIRED** for this narrow identity-safe policy correction; there is no architectural conflict beyond the approved P3-16 rule change.

## P3-17 — Build processing status and structure tree UI

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Make ingestion transparent to students.
- **Build:** Show user-friendly stage text, progress, partial failures, collapsible detected hierarchy; poll with backoff.
- **How it works:** Never show raw pgvector/worker jargon.
- **Dependencies:** Processing APIs
- **Tests / validation:** RTL + E2E processing states incl partial/failure.
- **Expected result:** Student understands when material is usable and limitations.
- **Definition of Done:** UX tests pass.
- **Authority:** Documents 20,21
- **Evidence / link:** P3-17 was implemented in PR [#137](https://github.com/KennethVier/hippocampus/pull/137) at final reviewed head `98a5b474d6fb6edc398153084b98195359bd7a1f` and merged into `main` as `cf9101fdb964ba3f2c8688baf634a8780800b5cb`. The final implementation exposes separate owner-scoped processing-status and detected-structure reads, resolves the authoritative active/latest MaterialVersion server-side, projects bounded student-safe stage/readiness/limitation information without worker, retry, storage, database, or raw internal jargon, reads meaningful stage progress from durable `processing_jobs`, and gates hierarchy availability on successful durable `STRUCTURE_DETECT` completion so a pre-existing DOCUMENT root cannot expose an incomplete tree. The frontend keeps TanStack Query as server-state owner, polls only `UPLOADED`/`PROCESSING` using the reviewed 5s → 10s → 20s → 30s capped schedule, stops on terminal readiness, treats transient request failure separately from material failure, fetches the hierarchy separately only after structure becomes available, renders partial/failure limitations and indeterminate progress conservatively, and provides an accessible recursive collapsible hierarchy with non-disclosure leaf nodes. Required backend integration, RTL, and Playwright coverage exercises durable job progress/public-stage projection, owner/foreign fail-closed behavior, recursive hierarchy ordering and latest-version resolution, root-before-completion versus completed structure availability, readiness/partial/failure UI states, bounded polling/backoff/terminal behavior, transient request failure, hierarchy transition without remount, and tree accessibility. Authoritative exact-head quality run [#374](https://github.com/KennethVier/hippocampus/actions/runs/34545281638) (ID `34545281638`) succeeded on `98a5b474d6fb6edc398153084b98195359bd7a1f` with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, and `phase2-gate` all successful; `backend-quality` completed backend tests, architecture tests, PostgreSQL/Testcontainers migrations and build, `frontend-quality` completed lint/typecheck/tests/build/audit, and the PR `security` job passed explicit commit-range secret scanning and introduced-dependency review. External general implementation review verdict is **APPROVED** with no unresolved general-review blocker. Independent adversarial security review verdict is **SECURITY PASS** for the P3-17 changed surface, with no unresolved blocking Critical, High, or Medium finding. The Expected Result and Definition of Done are satisfied: students receive bounded understandable processing/usable-state/limitation feedback and the detected hierarchy without exposing internal worker/storage/DB details; required UX tests are green. No P3-18 or Phase 4 behavior, migration, provider/RAG capability, undocumented architecture deviation, or ADR requirement was introduced. No current blocker remains, and Phase 3 remains unevaluated because P3-18 owns the phase gate.
- **Notes / blockers:** _None_

## P3-18 — Phase 3 large-material gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove 600+ page ingestion architecture works.
- **Build:** Run end-to-end large mixed PDF through extract/structure/visual/chunk/restart path.
- **How it works:** Resource use bounded; no duplicate outputs.
- **Dependencies:** All P3
- **Tests / validation:** Large fixture, restart, memory/progress validation.
- **Expected result:** Large textbook reaches pre-index structured state reliably.
- **Definition of Done:** Gate evidence recorded.
- **Authority:** Documents 21,25,26
- **Evidence / link:** P3-18 was implemented in PR [#141](https://github.com/KennethVier/hippocampus/pull/141) at final reviewed head `efe7989305a26162906bd697a974552a9a885647` and merged into `main` as `50e9cde7e849178d6e63fbbcecaf23b967db9780`. The gate generates a deterministic 601-page mixed medical PDF and exercises the real Phase 3 pipeline through MATERIAL_VALIDATE, MATERIAL_EXTRACT, STRUCTURE_DETECT, VISUAL_EXTRACT, NORMALIZE, and CHUNK, including native text, OCR-only content, tables, embedded visuals, hierarchy-aware visual provenance, conservative chunk overlap, progress bounds, worker heartbeat, simulated process loss, stale-job reclaim, exact retry/replay identity, and readiness at the pre-index boundary. Durable chunks, source links, and visual links are snapshotted before restart and reproduced exactly after reclaim without duplicate output; the gate also verifies no premature `EMBED` job is created. During final corrective validation, the large-material diagnostic confirmed legitimate conservative overlap outside a chunk's primary summary page range (`overlapOutsideChunkRange=2`, `primaryOutsideChunkRange=0`); readiness provenance was corrected narrowly so only non-overlap sources must lie inside the primary chunk range, with focused positive/negative integration coverage preserving fail-closed primary provenance. Local exact CI-parity command `.\mvnw.cmd -B -ntp -Dtest=LargeMaterialProcessingGateIT -DargLine=-Xmx768m test` passed with 1 test, 0 failures, 0 errors, 0 skips. Local `.\mvnw.cmd -B -ntp clean verify` passed with 756 tests, 0 failures, 0 errors, 8 skips and built the executable backend JAR. Authoritative exact-head quality run [#402](https://github.com/KennethVier/hippocampus/actions/runs/34741572796) (ID `34741572796`) succeeded with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` all successful; the isolated `phase3-gate` installed the validated OCR runtime and passed the 601-page gate under `-Xmx768m`. External general implementation review verdict is **APPROVED/PASS** with no unresolved correctness, architecture, concurrency, migration, testing, or scope blocker. Independent adversarial security review verdict is **SECURITY PASS** for the P3-18 changed surface, with no unresolved blocking Critical, High, or Medium finding and no manual security review requirement. The Expected Result and Definition of Done are satisfied, no new ADR or undocumented architecture deviation is required, and no current blocker remains.
- **Notes / blockers:** _None_

# Phase 4 — Knowledge Base + RAG Foundation

**Primary goal:** Authorized hybrid retrieval returns inspectable EvidencePackages before any generative AI.

**Implementation items:** 14

**Phase Gate State:** PASS

**Phase Gate Evidence:** Phase 4 is complete with P4-01 through P4-14 `Done`. The phase established generation-scoped and rebuildable chunk embeddings; provider-independent embedding boundaries; authorized PostgreSQL lexical and pgvector vector retrieval; deterministic hybrid candidate merging; application-owned `RetrievalScope` construction and ownership/lifecycle filtering before ranking; inspectable, source-grounded `EvidencePackage`s; canonical `SourceReference` materialization and authenticated resolution; and bounded linked visual evidence without introducing generative AI as an authorization, retrieval, or educational-state authority. P4-12 established Golden Retrieval Dataset v1 as the committed deterministic retrieval-quality baseline, covering representative Anatomy and Physiology EXACT, SEMANTIC, and MIXED queries across lexical, vector, and hybrid channels with Recall@K/Precision@K at K=1/3/5, plain full-ranked-list MRR, expected-section hit rate, explicit irrelevant-context rate, committed baseline verification, and v1 baseline-as-threshold enforcement. P4-13 established the dedicated PostgreSQL/pgvector RAG isolation release suite and demonstrated zero known unauthorized chunks across semantic-identical User A/User B corpora, deliberately stronger foreign retrieval candidates, forged foreign-only and mixed scopes, foreign Topic access, deleted Materials, historical MaterialVersions, inactive Chunks, inactive Topic/link state, DocumentNode narrowing, forged foreign nodes, and empty-scope fail-closed behavior; its independent security review verified that production lexical/vector ownership and lifecycle predicates are applied before ranking. P4-14 then exercised the completed source-grounded pipeline as an integrated Phase 4 acceptance gate using representative Anatomy exact, Physiology semantic, and linked supported-visual contexts through authenticated `BuildRetrievalScope` → lexical and deterministic pgvector retrieval → `HybridCandidateMerger` → `BuildEvidencePackage` → canonical source-reference materialization → authenticated `ResolveSourceReference`, without Gemini, Ollama, chat generation, provider routing, prompts, LLM query expansion, LLM reranking, or any other generative-model dependency. Required local P4-14 validation passed `Phase4RetrievalGateIntegrationTests`, `GoldenRetrievalEvaluationIntegrationTests`, `SourceReferenceIntegrationTests`, `RagIsolationReleaseIntegrationTests`, and `HippocampusArchitectureTests`; `node scripts/validation/validate.mjs backend` returned **VERDICT PASS**, including broad backend `clean verify`, packaged backend verification, and repository-root `git diff --check`. External implementation review of P4-14 at exact head `895feeec6126cfc360e1b6de75b6c07f2a0134b0` returned **APPROVED** with no unresolved correctness, architecture, retrieval, provenance, authorization, Golden-baseline, CI-gate, or phase-scope blocker. Exact-head GitHub Actions quality workflow #480 (`35455390804`) completed **SUCCESS**, with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, `phase3-gate`, and the new isolated `phase4-gate` all successful; `phase4-gate` requires all prior quality/phase gates to succeed before running `Phase4RetrievalGateIntegrationTests`. The security job scanned exact PR range `a7b9dcf0cea5b0c9c2bfaad426faa5b472dce87c..895feeec6126cfc360e1b6de75b6c07f2a0134b0` using pinned Gitleaks v8.28.0, scanning 1 commit / approximately 18.38 KB with **no leaks found**; dependency review found no introduced High-or-higher vulnerable package and no denied package. PR #172 was merged into `main` as `56c8f7a75317b5ad84996b29af42d1650dc2ead6`. Because PR #172 was merged before the mandatory independent security gate was executed, the independent `hippocampus-security-vulnerability-review` was completed immediately afterward against the exact unchanged implementation head `895feeec6126cfc360e1b6de75b6c07f2a0134b0` and returned **SECURITY PASS**, with no unresolved Critical, High, or Medium finding and no manual-security-review requirement; the review confirmed that P4-14 adds only integration-test, CI-gate, and tracker behavior, uses authenticated production retrieval/source-resolution boundaries, introduces no production authorization/retrieval/API/provider/frontend behavior, uses parameterized test persistence, adds no migration or dependency, performs no external AI call, preserves P4-13's zero-leakage gate, and does not weaken fail-closed retrieval or source-reference authorization. No implementation change occurred between the security-reviewed exact head and the merged implementation. The Document 26 Phase 4 completion criterion is therefore satisfied: given representative topic/query contexts, Hippocampus can reliably return correct authorized evidence before generative AI; authorization remains application-owned and occurs before ranking; retrieval quality remains measurable against the committed Golden baseline; zero cross-user retrieval leakage remains a release-gated invariant; resulting evidence is inspectable and traceable to canonical authorized sources; and the complete Phase 4 acceptance path is now durably enforced in CI. No current Phase 4 blocker or undocumented architectural deviation remains.


## P4-01 — Create IndexGeneration/ChunkEmbedding schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Version embedding indexes explicitly.
- **Build:** Create `index_generations` and `chunk_embeddings` with provider/model/dimension/chunking version/status and uniqueness.
- **How it works:** Generations never mix silently.
- **Dependencies:** P3 chunks
- **Tests / validation:** Migration/uniqueness/dimension metadata tests.
- **Expected result:** Embeddings are generation-scoped and rebuildable.
- **Definition of Done:** Tests pass.
- **Authority:** Document 18
- **Evidence / link:** P4-01 was implemented in PR [#144](https://github.com/KennethVier/hippocampus/pull/144) at final reviewed head `7e87715ef626acc4d70c1fc291808af5c1da013c` and merged into `main` as `31a1f518c49775b63f0366af6252eebe581da5ef`. V15 creates `index_generations` and `chunk_embeddings` with generation metadata, status and positive-dimension checks, generic pgvector `VECTOR` storage, documented foreign keys, and `UNIQUE(chunk_id, index_generation_id)`. PostgreSQL trigger enforcement preserves the invariant that each stored vector dimension matches its associated generation and serializes concurrent generation-dimension changes using `FOR SHARE` without unnecessarily serializing ordinary embedding writes. Focused PostgreSQL/Testcontainers validation passed with 5 tests, proving fresh V1→V15 migration, restart idempotency, sequential and concurrent dimension enforcement in both transaction orderings, generation-scoped uniqueness, cross-generation embeddings, and concurrent same-generation embedding writes. Local backend validation passed with 760 tests, 0 failures, 0 errors, and 8 skips; `git diff --check` passed. Exact-head GitHub Actions quality run #416 (ID `34802199503`) succeeded with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` all successful. External implementation re-review verdict is **APPROVED/PASS** with no unresolved correctness, architecture, concurrency, migration, testing, or scope blocker. Independent security review verdict is **SECURITY PASS** for the P4-01 changed surface, with no unresolved blocking Critical, High, or Medium finding and no manual security review requirement. The Expected Result and Definition of Done are satisfied, no P4-02+ behavior or undocumented architecture deviation was introduced, and no current blocker remains.
- **Notes / blockers:** *None*

## P4-02 — Implement embedding port

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Decouple retrieval indexing from provider.
- **Build:** Define EmbeddingPort and batch request/result contracts.
- **How it works:** Provider/model implementation selected by configuration/evaluation.
- **Dependencies:** Index schema
- **Tests / validation:** Fake adapter tests.
- **Expected result:** Chunk indexing is provider-independent.
- **Definition of Done:** Port tests pass.
- **Authority:** Documents 13,17
- **Evidence / link:** P4-02 was implemented in PR [#146](https://github.com/KennethVier/hippocampus/pull/146) at final reviewed head `559b0334d6217d7dd82ea563ef2d97156ddf33ed` and merged into `main` as `b802c7eca269c42595c496ca952567165fae5c5a`. The implementation adds the framework-independent `rag.port` embedding boundary: `EmbeddingPort`, immutable batch input/result and vector contracts, required provider/model/dimension metadata, optional model-version metadata, and provider-neutral input-token usage that explicitly distinguishes unavailable usage from a reported zero. Contract validation rejects null, empty, required blank metadata, supplied blank versions, negative reported usage, duplicate references, non-finite vectors, non-positive dimensions, and vector/model dimension mismatches while preserving defensive immutability. Three test-only fake adapters prove multi-input batching, caller-controlled UUID correlation, provider interchangeability without caller changes, provider-type containment, optional metadata handling, and dimension consistency without Spring, network, provider, persistence, or database dependencies. Focused validation passed 11 embedding contract tests and 9 ArchUnit tests with 0 failures, 0 errors, and 0 skips. Required backend validation passed with 771 tests, 0 failures, 0 errors, and 8 skips; `git diff --check` passed. Exact-head GitHub Actions quality run #421 (ID `34806538186`) completed successfully against `559b0334d6217d7dd82ea563ef2d97156ddf33ed`, including `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate`. External implementation re-review verdict is **APPROVED FOR COMMIT AND PR PUBLICATION / PASS**, with the prior optional-metadata blocker resolved and no remaining correctness, architecture, testing, provider-boundary, or scope blocker. Independent security review verdict is **SECURITY PASS** for the P4-02 changed surface, with no unresolved blocking Critical, High, or Medium finding and no manual security review requirement. The Expected Result and Definition of Done are satisfied: chunk indexing now has a provider-independent embedding contract, no P4-03+ behavior or undocumented architecture deviation was introduced, and no current blocker remains.
- **Notes / blockers:** _None_

## P4-03 — Implement initial embedding adapter

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Produce v1 embeddings using approved candidate/provider.
- **Build:** Implement selected Gemini embedding adapter initially; capture model/dimension/usage.
- **How it works:** No provider types escape adapter.
- **Dependencies:** P5 AI/provider secrets may be reused; can implement direct adapter here.
- **Tests / validation:** Contract/live smoke test with tiny quota.
- **Expected result:** Embeddings persist correctly.
- **Definition of Done:** Adapter and dimension tests pass.
- **Authority:** Documents 17
- **Evidence / link:** P4-03 implemented the initial direct Gemini embedding adapter behind the provider-independent `EmbeddingPort`. The backend imports the official Spring AI BOM at `2.0.1` and adds only `org.springframework.ai:spring-ai-google-genai-embedding`; the resolved AI path is Spring AI `2.0.1`, Google GenAI `1.65.0`, and the required Spring AI model/commons/template/retry transitive modules, with no chat, vector-store, Ollama, agent, memory, or provider-router dependency. `GeminiEmbeddingConfiguration` activates only when `hippocampus.rag.embedding.gemini.enabled=true`; normal startup remains credential-free, while enabled configuration fails closed for missing/blank `GEMINI_API_KEY`, blank model, or non-positive dimension. The configuration-owned candidate is `gemini-embedding-2` at dimension `768`. `GeminiEmbeddingAdapter` sends one unchanged text batch through Spring AI, correlates results by provider index to caller UUIDs, restores deterministic request order, validates exact cardinality, unique in-range indices, exact configured dimension, and finite immutable vectors, maps provider/model/version metadata, and preserves reported, zero, unavailable, and invalid usage semantics. Provider/client and malformed-response failures cross the port only as fixed-message provider-neutral failures without provider causes or sensitive payloads. Focused embedding/configuration/architecture validation passed 35 executed tests with 0 failures and 0 errors. The separately gated live smoke was then run with `GEMINI_API_KEY` set and `HIPPOCAMPUS_GEMINI_LIVE_TEST=true` using `.\mvnw.cmd -B -ntp "-Dtest=GeminiEmbeddingLiveSmokeTest" test`. The real Gemini smoke completed with **BUILD SUCCESS**: 1 test executed, 0 failures, 0 errors, 0 skips, test time 1.467 seconds, and total Maven time 4.234 seconds. It exercised the real `EmbeddingPort` path and verified caller correlation, model metadata, and configured 768-dimensional finite vectors. Required `node scripts/validation/validate.mjs backend` passed clean backend verification with 787 tests, 0 failures, 0 errors, and 9 skips; dependency review, architecture review, scope inspection, and `git diff --check` also passed. No P4-04 job/orchestration, persistence/upsert, repository, migration, retrieval, endpoint, frontend, prompt policy, multimodal, Ollama, chat, or later-phase behavior was introduced. Final validation verdict was **VALIDATION PASS**. External implementation review returned **APPROVED** at reviewed head `5099d35c45650e3d8ae0d2e36c29f2e8548aaab5`. Exact-head quality run #428 (`34812328875`) completed successfully, including `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and applicable phase gates. The security job scanned the complete PR commit range and reported no leaked secrets; dependency review found no blocking introduced dependency vulnerability. The mandatory independent `hippocampus-security-vulnerability-review` returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium security finding within the reviewed P4-03 scope. Implementation PR #149, `P4-03: Add Gemini embedding adapter`, was merged on 2026-09-14 with merge commit `f865ae18d279c70d9fa7327720349ecc26204744`. All required implementation, validation, external review, exact-head CI, security, and merge completion gates are satisfied.
- **Notes / blockers:** *None*

## P4-04 — Implement batched embedding jobs

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Index chunks efficiently and idempotently.
- **Build:** Create EMBED processing stage batching active chunks and upserting unique chunk+generation.
- **How it works:** Transient failures retry without duplicate vectors.
- **Dependencies:** Embedding port + jobs
- **Tests / validation:** Partial batch failure/retry tests.
- **Expected result:** All eligible chunks get one embedding per generation.
- **Definition of Done:** Idempotency tests pass.
- **Authority:** Documents 21
- **Evidence / link:** P4-04 implemented the durable provider-neutral `EMBED` processing stage in implementation PR [#151](https://github.com/KennethVier/hippocampus/pull/151). `EmbedMaterialVersion` reads only active chunks for one non-deleted material version in deterministic `chunk_index` order, submits bounded batches of unchanged canonical content through `EmbeddingPort` with chunk UUID correlation, verifies provider cardinality/reference/model/dimension compatibility, checks processing-job ownership before and after each provider call, and reports durable embedded/eligible counts. Provider calls execute outside database transactions; successful batches are persisted through the short transactional `PersistEmbeddingBatch` collaborator and `JdbcEmbeddingJobRepository`. PostgreSQL persistence uses generation-scoped `ON CONFLICT (chunk_id,index_generation_id) DO NOTHING`, locks and revalidates the owning material/version as non-deleted before writing, validates that every chunk is active and belongs to the requested material version, preserves existing valid rows on replay, and retains the V15 pgvector dimension invariant. Generation selection prefers exactly one `ACTIVE` generation, otherwise exactly one `BUILDING` generation, fails closed on ambiguity or incompatible provider/model/version/dimension metadata, and concurrency-safe initial generation creation records actual first-response metadata with `CHUNKER_V1`. Processing progression is handler-availability based: `CHUNK` durably advances to `EMBED` only when the handler exists, while `EMBED` stops before unavailable `INDEX`; no speculative P4-05+ indexing/retrieval behavior was introduced. Recovery classification maps provider failures to transient `EMBEDDING_PROVIDER_UNAVAILABLE` and invalid provider responses to fatal `EMBEDDING_RESPONSE_INVALID`. Deterministic validation proved bounded 7-at-3 batching (`3/3/1`), canonical input/correlation, durable progress, inactive-chunk exclusion, deletion fencing before work, between batches, and between provider return and persistence, provider calls outside transactions, partial-success durability followed by retry of only missing chunks, zero-call replay idempotency, malformed/mismatched response rejection, ownership-loss fencing, concurrent initial-generation creation, real pgvector persistence and dimension enforcement, generation-scoped uniqueness, ambiguous-generation fail-closed behavior, mixed-material batch rejection with complete rollback, and real `CHUNK -> EMBED` completion without speculative `INDEX`. Focused validation passed 19 tests: 7 unit tests and 12 PostgreSQL/Testcontainers tests, with 0 failures, 0 errors, and 0 skips. Required `node scripts/validation/validate.mjs backend` passed with 809 tests, 0 failures, 0 errors, and 9 skips; `git diff --check` passed. No schema migration or new dependency was introduced. External implementation review returned **APPROVED** at final reviewed head `2cc54e58b498b6c42ae4141233f1f3f30fa474f8`, with no unresolved correctness, concurrency, transaction-boundary, idempotency, architecture, processing-stage, testing, or P4-04 scope blocker. Exact-head GitHub Actions quality run #433 (`34833262229`) completed successfully against that reviewed head, including `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate`. The independent `hippocampus-security-vulnerability-review` returned **SECURITY PASS** with no unresolved blocking Critical, High, or Medium finding within the reviewed P4-04 surface; the review specifically verified job/material ownership boundaries, deletion-race fencing, provider-response validation, SQL/vector persistence integrity, replay/idempotency protections, secret handling, exceptional-condition fail-closed behavior, and the unchanged dependency surface. Implementation PR #151 was merged into `main` on 2026-09-14 with merge commit `e0bef69cd49e941e712c60b23fd7b54454dfa838`. All required implementation, validation, external review, exact-head CI, independent security, merge, Expected Result, and Definition of Done gates are satisfied. No undocumented architecture deviation or P4-05+ behavior remains.
- **Notes / blockers:** *None*

## P4-05 — Implement lexical search repository

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Support exact medical terms.
- **Build:** Build PostgreSQL FTS + pg_trgm search over active authorized chunks.
- **How it works:** Metadata ownership/version filters applied in SQL.
- **Dependencies:** Chunks
- **Tests / validation:** Queries for C5-T1, β1, CN VII etc.
- **Expected result:** Exact terms retrieve expected evidence.
- **Definition of Done:** Golden lexical tests pass.
- **Authority:** Documents 13,17
- **Evidence / link:** P4-05 implemented the provider-neutral PostgreSQL lexical search repository in implementation PR [#153](https://github.com/KennethVier/hippocampus/pull/153). `JdbcLexicalSearchRepository` performs candidate retrieval using PostgreSQL Full-Text Search with `to_tsvector('simple', content)` and `websearch_to_tsquery('simple', ...)`, case-insensitive literal matching with escaped `LIKE` metacharacters, and `pg_trgm` word similarity. The repository preserves canonical chunk content and provenance and exposes independent lexical ranking signals without introducing vector search, hybrid rank fusion, EvidencePackage construction, or LLM behavior. Authorization and retrieval eligibility are enforced inside the same PostgreSQL candidate query: chunks must be active, the owning material must belong to the requested user and not be deleted, the candidate material version must equal the material's active version and be explicitly included in the allowed material-version scope, and optional document-node restrictions are applied in SQL. Empty allowed-version scope fails closed. V16 adds partial GIN indexes for `to_tsvector('simple', content)` and `content gin_trgm_ops` over active chunks while reusing the existing `pg_trgm` extension; no new dependency or external search infrastructure was introduced. Deterministic PostgreSQL/Testcontainers coverage proved golden medical lexical retrieval for `C5-T1`, `CN VII`, `β1`, `Na+`, `IL-6`, and `posterior cord`, ordinary FTS behavior, case-insensitive retrieval, trigram typo matching, exact-before-fuzzy ordering, cross-user isolation, rejection of deliberately supplied foreign-version UUIDs, historical/non-active-version exclusion, inactive-chunk exclusion, deleted-material exclusion, document-node narrowing, empty-scope fail-closed behavior, literal `%`, `_`, and backslash escaping, SQL-injection-shaped input remaining data, caller result limits, deterministic tie ordering, provenance preservation, and installation of the V16 lexical indexes. Required `node scripts/validation/validate.mjs backend` returned **VALIDATION PASS** and `git diff --check` passed. External implementation review returned **APPROVED** at final reviewed head `49798a32fb9da3b0daf5029528791fabf3d5d7da`, with no unresolved correctness, SQL-authorization, cross-user-isolation, active-version, parameterization, ranking/indexing, provenance, architecture, testing, or P4-05 scope blocker. Exact-head GitHub Actions quality run #437 (`34843991793`) completed successfully against that reviewed head, including `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and applicable phase gates. The CI security job scanned the complete two-commit PR range with Gitleaks and reported no leaked secrets; dependency review reported no introduced High-or-higher vulnerable package and P4-05 introduced no dependency changes. The mandatory independent `hippocampus-security-vulnerability-review` returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium finding within the reviewed P4-05 surface. The independent review specifically verified authorization-before-ranking, cross-user and malicious-scope isolation, active/deleted/historical-material fencing, parameterized SQL, literal wildcard escaping, fail-closed empty scope, untrusted medical text handling, provenance integrity, exceptional-condition behavior, migration safety, secrets, and supply-chain impact. Implementation PR #153, `P4-05: Add lexical search repository`, was merged into `main` on 2026-09-14 with merge commit `976615cad28dd4d15de403fc7087871d7db30e8b`. All required implementation, Expected Result, Definition of Done, validation, external review, exact-head CI, independent security, and merge completion gates are satisfied. No undocumented architectural deviation or P4-06+ behavior remains.
- **Notes / blockers:** *None*

## P4-06 — Implement vector search repository

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Support semantic retrieval.
- **Build:** Implement pgvector similarity query constrained by allowed user/material/version scope.
- **How it works:** Authorization filters occur before ranking.
- **Dependencies:** Embeddings
- **Tests / validation:** User A/B similarity isolation test.
- **Expected result:** Semantically relevant chunks returned only from allowed scope.
- **Definition of Done:** Zero-leakage test passes.
- **Authority:** Documents 13,22
- **Evidence / link:** P4-06 implemented the provider-neutral vector search repository in implementation PR [#155](https://github.com/KennethVier/hippocampus/pull/155). `VectorSearchRepository`, `VectorSearchScope`, `VectorSearchRequest`, and source-traceable `VectorSearchHit` contracts were added with Spring-composed `JdbcVectorSearchRepository`. Exact PostgreSQL/pgvector cosine retrieval uses a `MATERIALIZED` authorized-candidate CTE so authorization and eligibility are enforced before distance calculation or ranking. Candidate predicates require the requested index generation, `ACTIVE` generation status, matching embedding dimension, active chunk, owning user, non-deleted material, candidate material version equal to the material's active version, explicit allowed-version membership, optional allowed-document-node membership, and positive stored embedding vector norm. Empty allowed-version scope fails closed; all-zero query vectors are rejected; zero-norm stored embeddings are excluded before ranking; missing, `BUILDING`, `INACTIVE`, `FAILED`, or dimension-incompatible generations return no candidates. Retrieval uses pgvector cosine distance with finite `1 - cosine_distance` similarity values and deterministic ordering by distance, chunk index, then chunk UUID while preserving canonical content and source provenance. PostgreSQL 18 + pgvector Testcontainers validation passed 10 vector repository tests covering known-vector cosine ranking, result limits, provenance, node narrowing, historical/deleted/inactive exclusion, generation isolation, dimension mismatch, deterministic ties, mixed and zero-only zero-norm candidate exclusion, and zero cross-user leakage. The User A/B security case proved that User B's semantically identical and mathematically perfect vectors remain excluded from User A's results even when User B's material-version UUID is deliberately included in the supplied scope; a forged foreign-only scope returned zero rows. Seven focused request/hit tests and ten architecture tests passed. Required `node scripts/validation/validate.mjs backend` returned **VALIDATION PASS** with 841 tests, 0 failures, 0 errors, and 9 skips; `git diff --check` passed. External implementation review initially identified the zero-norm stored-vector edge and, after correction at final reviewed head `fc2453a54752afe7df65877c93c471e5d06ae3b9`, returned **APPROVED** with no remaining correctness, authorization, generation, pgvector, provenance, architecture, testing, or P4-06 scope blocker. Exact-head GitHub Actions quality run #442 (`34858555012`) completed successfully, including `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate`. The exact-head security job scanned the full two-commit PR range with Gitleaks and reported no leaked secrets; dependency review reported no introduced High-or-higher vulnerable package or denied dependency, and P4-06 introduced no dependency changes. The mandatory independent `hippocampus-security-vulnerability-review` returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium finding in the reviewed P4-06 scope. The security review specifically verified authorization before vector ranking, cross-user and forged-scope isolation, active/deleted/historical-material fencing, generation status and dimension isolation, parameterized SQL, query and stored zero-vector handling, finite similarity enforcement, provenance integrity, exceptional-condition fail-closed behavior, secrets, configuration, and supply-chain impact. Implementation PR #155, `P4-06: Add vector search repository`, was merged into `main` on 2026-09-14 with merge commit `eac9804d495f9343327f90210ccb1f33bcdc27db`. All required implementation, Expected Result, Definition of Done, validation, external review, exact-head CI, independent security, and merge completion gates are satisfied. No migration, new dependency, ANN index, provider call, controller, frontend change, undocumented architectural deviation, or P4-07+ behavior remains.
- **Notes / blockers:** *None*

## P4-07 — Implement hybrid candidate merge

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Combine lexical and semantic strengths.
- **Build:** Merge/dedupe candidates using configurable scoring/rank fusion strategy.
- **How it works:** No LLM needed for base retrieval.
- **Dependencies:** Lexical + vector repos
- **Tests / validation:** Golden cases: exact, semantic, mixed.
- **Expected result:** Hybrid improves or matches expected retrieval.
- **Definition of Done:** Offline metrics recorded.
- **Authority:** Documents 13
- **Evidence / link:** P4-07 implemented deterministic, provider-neutral hybrid candidate fusion in implementation PR [#157](https://github.com/KennethVier/hippocampus/pull/157). `HybridCandidateMerger`, `HybridCandidate`, `HybridFusionPolicy`, `HybridLexicalSignal`, and `HybridVectorSignal` were added in `com.hippocampus.rag.application` over already-authorized and already-ranked `LexicalSearchHit` and `VectorSearchHit` inputs. The balanced Reciprocal Rank Fusion policy uses `fusionScore = 1.0 / (60 + lexicalRank) + 1.0 / (60 + vectorRank)`, with missing-channel contribution zero; configurable weights must be finite and non-negative, at least one weight must be positive, and `rrfK >= 1`. Raw FTS, trigram, exact-match, and cosine values remain diagnostics rather than directly comparable fusion inputs. Candidates deduplicate by `chunkId`; duplicate IDs within either input channel fail closed, and a shared chunk must have identical canonical material, version, node, chunk, content, page, heading, content-type, extraction-method, and quality provenance across both channels or merging fails with `IllegalStateException`. Final ordering is fusion score descending then chunk UUID ascending before the caller limit, with immutable results and defensively copied heading provenance. The P4-07 synthetic offline baseline, intentionally separate from the later P4-12 formal Golden Retrieval Dataset, passed exact lexical (`C5-T1`), semantic-only (`wrist drop`), and mixed lexical/semantic (`β1 receptor` / `SA node automaticity`) fixtures. Every fixture achieved Recall@3 = `1.0` and MRR = `1.0`; the mixed rank-2/rank-2 dual-channel candidate ranked ahead of both rank-1 single-channel competitors, demonstrating complementary lexical and semantic retrieval behavior. Focused validation passed 36 P4-07 tests, including the three offline metric cases, and all 10 architecture tests passed. Required `node scripts/validation/validate.mjs backend` returned **VALIDATION PASS** with 877 tests, 0 failures, 0 errors, and 9 skips; `git diff --check` passed. External implementation review at final head `dabf1b101d9df5419aebbfd427f7a34d3c083cbb` returned **APPROVED** with no unresolved correctness, architecture, scope, fusion, provenance-integrity, testing, or security-readiness issue. The mandatory independent `hippocampus-security-vulnerability-review` returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium finding. The review verified that P4-07 cannot widen authorization scope because it performs no retrieval or persistence operation, that authorization remains enforced by the upstream lexical/vector repositories before ranking, that provenance disagreement and duplicate ambiguity fail closed, that invalid numeric/policy states cannot silently propagate, and that no SQL, command, path, rendering, provider, prompt, API, session, upload, or external trust boundary was introduced. Exact-head GitHub Actions quality run #446 (`34866681355`) completed successfully, including `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate`. The exact-head security job scanned the PR commit range with Gitleaks and reported no leaked secrets; dependency review reported no introduced High-or-higher vulnerable or denied package, and P4-07 added no dependency. Implementation PR #157 was merged into `main` with merge commit `a9a82905a00e38c9af58cea96a8a9e0bcb4205b6`. All implementation, Expected Result, Definition of Done, validation, external review, exact-head CI, independent security review, and merge gates are satisfied. No repository orchestration, centralized `RetrievalScope`, `EvidencePackage`, `SourceReference`, retrieval inspector, formal golden dataset, model/metadata reranking, LLM behavior, API/controller, frontend, migration, dependency, or other P4-08+ behavior was introduced.
- **Notes / blockers:** *None*

## P4-08 — Implement retrieval scope builder

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Derive authorized search scope from task/topic/material links.
- **Build:** Build `RetrievalScope` from authenticated user, topic, active material versions/nodes, and grounding mode.
- **How it works:** Client cannot widen scope.
- **Dependencies:** Retrieval repositories and material/topic relationships
- **Tests / validation:** Cross-user and inactive-version scope tests.
- **Expected result:** Every retrieval is scoped centrally.
- **Definition of Done:** Scope tests pass.
- **Authority:** Documents 13,22
- **Evidence / link:** P4-08 implemented the centralized, server-owned RAG retrieval authorization boundary in implementation PR [#159](https://github.com/KennethVier/hippocampus/pull/159). Provider/framework-neutral `GroundingMode`, `RetrievalScope`, and `RetrievalScopeTarget` domain contracts were added. `BuildRetrievalScope.Query` accepts only `topicId` and `GroundingMode`; authenticated ownership is derived exclusively from `CurrentUser.authenticatedUser().userId()`, so callers cannot supply or widen authorization through user, Material, MaterialVersion, or DocumentNode identifiers. `JdbcRetrievalScopeSourceRepository` resolves eligible scope rows using bound parameters and requires an ACTIVE requested Topic under an ACTIVE Subject owned by the authenticated user, an ACTIVE `MaterialTopicLink`, a same-user non-DELETED Material, and a non-null current `materials.active_version_id`. Material-level links with a null explicit version resolve to the current active version; explicit MaterialVersion links are eligible only when equal to that active version, excluding historical versions. Optional DocumentNode links must resolve against the same current active MaterialVersion. Node rows coalesce by MaterialVersion, while any whole-version authorization for that version dominates narrower node rows. `GENERAL_KNOWLEDGE`, `SOURCE_FIRST`, and `STRICT_SOURCE` preserve identical ownership scope and cannot widen authorization. Flyway V17 (`V17__enable_material_topic_link_document_nodes.sql`) removed the obsolete Phase-2 node-disable constraint while retaining the node-requires-version rule and adding the restrictive composite `(document_node_id, material_version_id) -> document_nodes(id, material_version_id)` foreign key. The former duplicated `LexicalSearchScope` and `VectorSearchScope` contracts were removed and lexical/vector requests now consume the central `RetrievalScope`. Both search repositories retain independent defense-in-depth checks for owning user, non-DELETED Material, active Chunk, current MaterialVersion, and explicit scope membership; vector retrieval additionally preserves ACTIVE generation, embedding-dimension, and zero-norm protections. Whole-version-only, node-only, mixed, and empty scopes are supported without invalid empty `IN ()` SQL. Mixed-scope regression tests proved that all eligible chunks from a whole Version A remain searchable while Version B is restricted to its specifically authorized node, and a mathematically better unauthorized vector candidate is excluded before cosine ranking. Cross-user, foreign Topic, malicious cross-user link, archived Subject/Topic, inactive link, deleted Material, missing active version, historical version, malformed node, and mismatched node/version cases fail closed. Focused P4-08 domain/application/request, resolver, search, Flyway, and architecture validation passed 56 tests, followed by 7 updated MaterialTopicLink regression tests; all 10 architecture tests passed. Required `node scripts/validation/validate.mjs backend` returned **VALIDATION PASS** with 884 tests, 0 failures, 0 errors, and 9 skips; `git diff --check` passed. External implementation review at final reviewed head `fa5ce47d9b287320f94259cebf43511dfcdc1cba` returned **APPROVED** with no unresolved correctness, architecture, authorization, migration, testing, or P4-08 scope blocker. The mandatory independent `hippocampus-security-vulnerability-review` subsequently returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium finding. The security review verified BOLA/cross-user isolation, `CurrentUser` ownership derivation, active Topic/Subject/Material/version fencing, client scope-widening resistance, node/version integrity, authorization-before-ranking, GroundingMode non-widening, parameterized SQL, fail-closed exceptional behavior, V17 migration integrity, secrets, configuration, and supply-chain impact. Exact-head GitHub Actions quality run #450 (`34934485909`) completed successfully with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` all green. Gitleaks scanned the explicit implementation commit range and found no leaked secrets; dependency review found no introduced High-or-higher vulnerable or denied package, and P4-08 introduced no dependency. Implementation PR #159 was merged into `main` on 2026-09-15 with merge commit `c72411e21ebdface1719e0a77534fdd74d00b230`. All required implementation, Expected Result, Definition of Done, validation, external review, independent security review, exact-head CI, and merge completion gates are satisfied. No P4-09 `EvidencePackage`, SourceReference resolution, retrieval inspector, formal golden dataset, retrieval/embedding orchestration, LLM/provider behavior, controller/API, frontend behavior, ranking change, external service, dependency, or undocumented architectural deviation was introduced.
- **Notes / blockers:** *None*

## P4-09 — Implement EvidencePackage builder

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Return bounded, source-traceable context.
- **Build:** Create chunks, visuals, SourceReferences, quality/limitations and diagnostics payload.
- **How it works:** Prompt layer receives normalized evidence, not SQL rows.
- **Dependencies:** Hybrid retrieval
- **Tests / validation:** Unit/integration package tests.
- **Expected result:** EvidencePackage has valid sources and quality.
- **Definition of Done:** Source resolution tests pass.
- **Authority:** Documents 13,19
- **Evidence / link:** P4-09 implemented the normalized, bounded, source-traceable RAG evidence boundary in implementation PR [#161](https://github.com/KennethVier/hippocampus/pull/161). The implementation introduced immutable provider/framework-neutral `EvidencePackage`, `EvidenceChunk`, `EvidenceVisual`, package-local `EvidenceSourceReference`, `EvidenceReferenceKind`, `EvidencePackageBudget`, typed `EvidenceLimitation`/`EvidenceLimitationCode`, qualitative `RetrievalQuality`, and factual `RetrievalDiagnostics` contracts. `BuildEvidencePackage.Command` accepts only the server-owned `RetrievalScope`, already-ranked `HybridCandidate` values, explicit retrieval quality, and server-selected chunk/visual budget. It preserves hybrid ranking order and canonical source text verbatim, rejects duplicate chunk candidates, and revalidates every candidate with centralized `RetrievalScope.allows(...)` before packaging. Whole-version and node-restricted authorization semantics remain centralized rather than being reimplemented in another scope type. `JdbcEvidenceVisualRepository` uses parameterized SQL and fixed application-owned authorization clauses over `chunk_visual_links`, active `chunks`, `material_versions`, owning/non-DELETED/current `materials`, and same-version `visual_assets`. It independently checks both selected-chunk authorization and visual authorization, so an authorized node-scoped chunk cannot implicitly authorize a linked visual from another node or a null-node visual; whole-version and mixed scopes preserve their intended breadth. SUPPORTED visuals are included, LIMITED visuals are included with `LIMITED_VISUAL_INTERPRETATION`, and UNASSESSED/UNSUPPORTED/FAILED visuals are excluded with `VISUAL_EXCLUDED_BY_INTERPRETATION_STATUS`. Multi-chunk visual associations deduplicate to one `EvidenceVisual`, union linked chunk IDs and relationship types, and fail closed on conflicting visual provenance or metadata. Evidence is bounded using explicit `maxChunks`/`maxVisuals`; truncation produces deterministic `CHUNK_BUDGET_APPLIED` and `VISUAL_BUDGET_APPLIED` limitations rather than introducing a universal retrieval top-K. Retrieval quality is intentionally separate from source extraction/OCR quality: STRONG/LIMITED require selected chunk evidence, INSUFFICIENT may be empty and records `INSUFFICIENT_EVIDENCE`, while FAILED rejects candidates, skips visual retrieval, emits no evidence/source references, and records `RETRIEVAL_FAILED`. Additional deterministic limitations cover limited/poor chunk source quality and limited/excluded visual interpretation. Package-local CHUNK/VISUAL `EvidenceSourceReference` records preserve machine provenance without implementing P4-10 persistence/resolution; `EvidencePackage` validates that every chunk and visual has exactly one matching reference, rejects duplicate/dangling/fabricated references, validates material/version/node/page provenance agreement, validates exact diagnostics/evidence consistency, and prevents FAILED packages from carrying trusted evidence. `RetrievalDiagnostics` records candidate count, selected chunk count/IDs, selected visual IDs, actual source material IDs, selected vector index-generation IDs, and retrieval quality without fabricating unavailable latency/model/token metadata. Focused validation passed 24 P4-09 domain/application/PostgreSQL tests, 3 RetrievalScope regression tests, and all 10 architecture tests (37 focused tests total). Required backend validation returned **VALIDATION PASS** with 908 tests, 0 failures, 0 errors, and 9 skips; `git diff --check` passed. External implementation review at final implementation head `880f0aa55742ec8ace5d9db38077a84f083775c8` returned **APPROVED** with no unresolved correctness, architecture, authorization, evidence-integrity, validation, or P4-09 scope blocker. The mandatory independent adversarial `hippocampus-security-vulnerability-review` subsequently returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium finding. Security review verified candidate scope revalidation, cross-user/current-version/active-source fencing, independent visual-node authorization, package-local source-reference integrity, parameterized SQL, prompt-like source content remaining inert data, absence of private storage-key exposure/source-text logging, and fail-closed exceptional behavior. Exact-head GitHub Actions quality run #454 (`34946448283`) completed successfully with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` all green. The security job scanned the exact PR range with pinned Gitleaks and reported no leaked secrets; dependency review reported no introduced High-or-higher vulnerable or denied package, and P4-09 added no dependency. Implementation PR #161 was merged into `main` with merge commit `7407d1acd2c276291f1a1853d13cc74cd86e2fea`. No Flyway migration, canonical/persisted SourceReference resolver, stable citation ID, learner-facing display label, reference lookup/opening flow, retrieval inspector, Golden Retrieval Dataset, full RAG isolation gate, ContextAssembler, `SOURCE_CONTEXT`, prompt/provider behavior, controller/API, frontend, ranking change, dependency, or other P4-10+ behavior was introduced. All P4-09 implementation, Expected Result, Definition of Done, validation, external review, independent security review, exact-head CI, and merge gates are satisfied.
- **Notes / blockers:** *None*

## P4-10 — Implement source reference resolver

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Make citations stable and authorized.
- **Build:** Create SourceReference records/resolution to page/node/chunk/visual and learner-facing labels.
- **How it works:** Reference ID alone never bypasses authorization.
- **Dependencies:** EvidencePackage
- **Tests / validation:** SourceReference security tests.
- **Expected result:** Valid references open correct source.
- **Definition of Done:** Security tests pass.
- **Authority:** Documents 18,22
- **Evidence / link:** P4-10 implemented materials-owned canonical `SourceReference` persistence and authorization-safe source resolution in implementation PR [#163](https://github.com/KennethVier/hippocampus/pull/163). Flyway `V18__create_source_references.sql` introduced the authoritative SourceReference schema with Material/MaterialVersion, optional DocumentNode/Chunk/Visual/Page/timestamp targets, deterministic learner-facing display labels, restrictive same-version composite foreign keys, meaningful-target/page/timestamp/range checks, chunk-versus-visual exclusivity, canonical `UNIQUE NULLS NOT DISTINCT` identity, and justified target-resolution indexes. Canonical SourceReference ownership remains in `materials`; `SourceReference`, sealed page/node/chunk/visual target contracts, `CreateSourceReferences`, `ResolveSourceReference`, `SourceReferenceRepository`, `SourceReferenceSeed`, and `JdbcSourceReferenceRepository` remain materials-owned, while an explicit architecture rule prevents `materials -> rag` dependency. Both creation and resolution derive the authoritative user exclusively through `CurrentUser.authenticatedUser().userId()` and do not accept caller-controlled user identity. Creation requires the owning non-DELETED Material, exact current active MaterialVersion, and valid target provenance; active Chunk state is required where applicable. Node/page provenance for Chunk and Visual targets is derived from authoritative PostgreSQL state rather than caller-supplied redundant metadata. Single-page chunks retain their canonical page; multi-page chunks deliberately store no fabricated page. Creation is transactional, rejects duplicate primary targets, preserves input order, locks authoritative source rows during creation, and uses concurrency-safe canonical upsert so repeated registration returns the same SourceReference UUID and `createdAt` while allowing deterministic labels to refresh from current authoritative metadata. Labels are plain text generated from authoritative Material title, optional page, and nonblank DocumentNode title; they contain no internal UUID and use no LLM. `ResolveSourceReference` accepts only the SourceReference UUID, re-derives the authenticated user, and resolves only while the Material remains owned/non-DELETED, the referenced MaterialVersion remains the Material's active version, and referenced Chunk/Node/Visual/Page targets remain valid; Chunk references additionally require the Chunk to remain active. Random/fabricated IDs, foreign-user references, deleted Materials, historical versions, inactive Chunks, missing targets, and malformed/inconsistent references converge on the same sanitized `SOURCE_REFERENCE_NOT_FOUND` failure, preventing the SourceReference ID from becoming an existence/authorization oracle. Resolver output contains canonical source identity/provenance only and exposes no storage key, filesystem path, source binary, raw source text, signed URL, or permanent object URL. `MaterializeEvidenceSourceReferences` provides the narrow P4-09 bridge, mapping package-local CHUNK/VISUAL `EvidenceSourceReference` values into materials-owned targets in package order without mutating the `EvidencePackage`; canonical authorization is rechecked during materialization and repeated materialization returns stable SourceReference IDs. Focused P4-10/P4-09 regression/architecture validation passed 48 tests with 0 failures/errors, including 10 PostgreSQL/Testcontainers SourceReference scenarios and all 11 architecture tests. Full-history Flyway validation successfully applied all 18 migrations from an empty schema and repeated cleanly. Required backend validation returned **VALIDATION PASS** with 922 tests, 0 failures, 0 errors, and 9 skips; packaged backend build and `git diff --check` passed. External implementation review at final implementation head `8674805ccd8babbf1237b8694fdff73576eb2295` returned **APPROVED** with no unresolved correctness, architecture, authorization, persistence, migration, validation, or scope blocker. Mandatory independent adversarial security review at the same exact head returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium finding. The review verified BOLA/IDOR resistance, server-owned CurrentUser identity, uniform foreign/missing-reference behavior, current-version/deleted/inactive fencing, canonical provenance integrity, transactional batch rollback, concurrency-safe stable IDs, parameterized SQL, no private-source exposure, and fail-closed stale-reference behavior. Exact-head GitHub Actions quality run #458 (`34987234227`) completed successfully with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` all green. The exact PR range `e181159207a04859c78f4b75c878f047e1d8527b..8674805ccd8babbf1237b8694fdff73576eb2295` was scanned using pinned Gitleaks v8.28.0: one commit / approximately 59.86 KB scanned, no leaked secrets found. Dependency review found no introduced High-or-higher vulnerable package and no denied package; P4-10 added no external dependency. Implementation PR #163 was merged into `main` with merge commit `d96bae41fd09e1bb0c594d6bfa0462463ad424c4`. No controller/API, source-file streaming, signed URL generation, object-storage delivery, P4-11 retrieval inspector, P4-12 Golden Retrieval Dataset, P4-13 full RAG isolation suite, retrieval orchestration, ContextAssembler, `SOURCE_CONTEXT`, prompt/provider behavior, frontend behavior, timestamp navigation behavior, or other P4-11+ scope was introduced. All P4-10 implementation, Expected Result, Definition of Done, validation, external review, independent security review, exact-head CI, and merge gates are satisfied.
- **Notes / blockers:** *None*

## P4-11 — Create developer retrieval inspector

- **Workstream:** RAG
- **Priority:** Should
- **Status:** Done
- **Goal:** Let team inspect RAG before AI.
- **Build:** Protected local/admin diagnostic endpoint/tool shows query, candidate IDs/scores/headings/quality without exposing private text broadly.
- **How it works:** Used only for development/authorized diagnostics.
- **Dependencies:** RAG services
- **Tests / validation:** Manual/golden retrieval review.
- **Expected result:** RAG can be debugged independently of LLM.
- **Definition of Done:** Inspector available locally and access-controlled.
- **Authority:** Documents 24,26
- **Evidence / link:** P4-11 implemented the protected developer retrieval inspector at `POST /api/dev/rag/inspect` in implementation PR #165. The inspector is available only when the `local` Spring profile is active and `hippocampus.rag.inspector.enabled=true`; only `application-local.yml` enables the feature, while default and pilot profiles keep the inspector absent. The endpoint remains inside the existing authenticated `/api/**` session boundary and normal CSRF protection, with tests proving unauthenticated requests return `401 AUTHENTICATION_REQUIRED`, authenticated requests without CSRF return `403 CSRF_VALIDATION_FAILED`, and authenticated requests with valid CSRF reach the inspector. The request contract accepts only `topicId`, exact unmodified `query`, and `groundingMode`; it accepts no caller-owned user ID, Material/MaterialVersion/DocumentNode scope, index-generation ID, query vector, fusion weight, diagnostic limit, or arbitrary RetrievalScope. `InspectRetrieval` derives authorization first through `BuildRetrievalScope` and `CurrentUser`. Empty authorized scope short-circuits lexical search, ACTIVE-generation lookup, embedding-provider invocation, vector search, and hybrid retrieval. Lexical and vector repositories retain authorization defense in depth through authenticated-user ownership, active MaterialVersion, non-DELETED Material, active Chunk, and authorized version/node predicates before ranking. Diagnostic results expose only privacy-safe metadata including authorized scope, candidate IDs, provenance, heading paths, page ranges, quality classifications, ranks, lexical/vector/hybrid scores, index-generation metadata, candidate counts, and total duration. Existing retrieval/merge objects may internally carry source content, but source content is never copied into `RetrievalInspection` or the HTTP response. The response additionally excludes authenticated user ID, storage keys, signed URLs, source binaries, filesystem paths, prompts, student answers, provider payloads, and provider exception details. `ActiveIndexGenerationRepository` and `JdbcActiveIndexGenerationRepository` read only `ACTIVE` index generations, return empty when none exist, return the single generation when exactly one exists, and fail closed if multiple ACTIVE generations are present; no BUILDING-generation fallback is reused. Vector diagnostics remain optional when no `EmbeddingPort` or ACTIVE generation exists. Query embedding uses one unchanged query with a fresh correlation UUID and validates result count, correlation, model/provider/version metadata, vector dimension, and non-zero usability before vector retrieval. Known provider failures map to fixed diagnostic states without exposing provider errors. Existing `HybridCandidateMerger` and fusion policy are reused unchanged, supporting lexical-only, vector-only, and combined diagnostics without introducing new ranking policy. Focused P4-11 validation passed 28 tests, architecture validation passed all 11 architecture tests, and the profile-start regression passed 3 tests. Full backend validation returned **VALIDATION PASS** with 937 tests, 0 failures, 0 errors, and 9 skipped; `git diff --check` passed. The production-composed PostgreSQL/Testcontainers smoke used a synthetic `posterior cord` query and demonstrated the authorized chunk ID, `Posterior Cord` heading, page 12, STRONG quality, lexical/vector/hybrid ranking signals, and active generation while excluding an otherwise stronger foreign-user candidate, the foreign candidate UUID, and both private source-text sentinels from the serialized response. External implementation review at final implementation head `35d01fd920dba479523e30c5edc4b04f5e6a9432` returned **APPROVED** with no unresolved correctness, architecture, authorization, privacy, retrieval, configuration, or scope blocker. The mandatory independent adversarial security review at the same exact head returned **SECURITY PASS**, with no unresolved blocking Critical, High, or Medium finding. The review verified BOLA/IDOR resistance, server-owned scope, authorization-before-ranking, authenticated session and CSRF enforcement, local-only configuration, cross-user retrieval isolation, privacy-safe diagnostic projection, SQL parameterization, provider/error sanitization, fail-closed ACTIVE-generation and embedding handling, secret scanning, and dependency/supply-chain impact. Exact-head GitHub Actions quality run #463 (`35058790116`) completed successfully with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` all green. CI scanned exact PR range `d087b48f33aba3a45875c45dcfe1f1d3db1c31d6..35d01fd920dba479523e30c5edc4b04f5e6a9432` using pinned Gitleaks v8.28.0: 2 commits / approximately 65.63 KB scanned with no leaks found. Dependency review detected no introduced High-or-higher vulnerable package and no denied package. P4-11 introduced no dependency or schema migration. Implementation PR #165 was merged into `main` with merge commit `d92408bf6ab24f30abeb3d1fb138f0fe891ab43c`. No P4-12 Golden Retrieval Dataset, Recall@K/Precision@K/MRR quality thresholds, P4-13 release isolation suite, production retrieval orchestration, query expansion, new reranking policy, ContextAssembler, `SOURCE_CONTEXT`, prompt/AI generation, frontend inspector UI, admin-role system, source preview/delivery, signed URLs, external dependency, migration, or other later-phase behavior was introduced. All P4-11 implementation, Expected Result, Definition of Done, validation, external review, independent security review, exact-head CI, and merge gates are satisfied.
- **Notes / blockers:** *None*

## P4-12 — Create Golden Retrieval Dataset v1

- **Workstream:** Testing
- **Priority:** Must
- **Status:** Done
- **Goal:** Establish measurable retrieval quality baseline.
- **Build:** Create versioned queries with expected/acceptable sections/chunks and irrelevant negatives.
- **How it works:** Use authorized synthetic/public fixtures.
- **Dependencies:** RAG complete
- **Tests / validation:** Calculate Recall@K/Precision@K/MRR as appropriate, canonical baseline verification against committed `baseline.json`, v1 baseline-as-threshold policy equality enforced.
- **Expected result:** Baseline quality known before AI phase.
- **Definition of Done:** Dataset committed; thresholds recorded.
- **Authority:** Documents 15,25
- **Evidence / link:** P4-12 implemented Golden Retrieval Dataset v1 in implementation PR #167 using versioned resources under `backend/src/test/resources/rag/golden-retrieval/v1/`: `dataset.json`, `corpus.json`, `baseline.json`, `thresholds.json`, and `README.md`. Dataset v1.0.0 contains 10 deterministic Anatomy/Physiology retrieval cases spanning EXACT, SEMANTIC, and MIXED query categories, with authorized synthetic fixtures, expected chunks/sections, acceptable alternatives, explicit irrelevant negatives, K values `[1,3,5]`, and primary K=3. Evaluation exercises production PostgreSQL/pgvector retrieval components through case-specific `BuildRetrievalScope`, lexical search, deterministic direct query vectors through `VectorSearchRepository`, and existing `HybridCandidateMerger`; no live `EmbeddingPort`, Gemini/Ollama/OpenAI provider, or external AI service participates. Metrics are calculated separately for Lexical, Vector, and Hybrid channels using Recall@K and Precision@K at K=1/3/5, plain full-ranked-list MRR using only expected chunks, primary-K expected-section hit rate, and explicit irrelevant-context rate. Typed `GoldenRetrievalBenchmarkContract` validation enforces exact dataset version, primary K, K values, case/channel/K coverage, finite normalized metrics, plain-MRR semantics, observed-versus-committed baseline equality, and v1 baseline-as-threshold equality; `baseline.json` and `thresholds.json` are intentionally identical for v1 so thresholds cannot be silently relaxed, missing, or auto-lowered. Resource validation rejects blank queries, invalid/non-finite/zero query vectors, invalid vector dimensions, broken MaterialVersion→Material or DocumentNode→MaterialVersion relationships, invalid extraction methods, duplicate/non-positive chunk indexes, non-finite embeddings, unauthorized expected/acceptable/irrelevant evidence, and insufficient authorized candidates for maximum K. The seeder persists declared chunk indices directly, keeping evaluation order deterministic. Visual relevance is explicitly **NOT MEASURED** in v1 because no production visual-retrieval search path exists in P4-12 scope; no visual metric or later retrieval behavior was fabricated. Focused Golden Retrieval, lexical, vector, hybrid, RetrievalScope, benchmark-contract, MRR-semantics, and architecture validation passed **91 tests, 0 failures, 0 errors, and 0 skips**. Required backend validation via `node scripts/validation/validate.mjs backend` returned **VALIDATION PASS** with Maven verification completing **962 tests, 0 failures, 0 errors, and 9 skips**; packaged backend build and `git diff --check` passed. External implementation review at final implementation head `dfc8eba6ef5e60c402ff715f0eafb6f162a5dda7` returned **APPROVED** with no unresolved benchmark-integrity, correctness, architecture, authorization, validation, or P4-12 scope blocker. The mandatory independent `hippocampus-security-vulnerability-review` at the same exact head returned **SECURITY PASS**, with no unresolved Critical, High, or Medium finding; review verified test-only production impact, synthetic fixture privacy, authorization through production `BuildRetrievalScope`, malformed benchmark fail-closed behavior, parameterized PostgreSQL fixture access, absence of secrets/live provider calls, and no runtime authorization bypass introduced by the benchmark. Exact-head GitHub Actions quality workflow #470 (`35447620687`) completed **SUCCESS** with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` successful. The security job scanned the exact implementation range `aa7d121b5489edb47eac835c0761193e336c5554..dfc8eba6ef5e60c402ff715f0eafb6f162a5dda7` using pinned Gitleaks v8.28.0: 4 commits / approximately 163.89 KB scanned with no leaks found; dependency review found no introduced High-or-higher vulnerable package and no denied package. P4-12 introduced no production retrieval tuning, new ranking/fusion algorithm, migration, runtime evaluation table/service, API endpoint, provider dependency, frontend behavior, P4-13 isolation-suite implementation, or P4-14 Phase 4 gate behavior. Implementation PR #167 was merged into `main` with merge commit `8091bcbee078c408352988917709c4402cb9a7aa`. The Golden Retrieval Dataset, deterministic baseline, recorded/enforced thresholds, measurable pre-AI retrieval quality baseline, required validation, external review, independent security gate, exact-head CI, merge, and Definition of Done are satisfied.
- **Notes / blockers:** *None*

## P4-13 — Run RAG isolation release suite

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove zero cross-user leakage.
- **Build:** Execute semantic-identical User A/B corpora, inactive/deleted material and forged scope tests.
- **How it works:** Scope filtering must happen before ranking.
- **Dependencies:** RAG complete
- **Tests / validation:** Automated security suite.
- **Expected result:** 0 unauthorized chunks ever returned.
- **Definition of Done:** Gate passes.
- **Authority:** Documents 22,25
- **Evidence / link:** P4-13 implemented the dedicated PostgreSQL/Testcontainers `RagIsolationReleaseIntegrationTests` release suite in implementation PR #170, exercising the production `BuildRetrievalScope`, `JdbcRetrievalScopeSourceRepository`, `JdbcLexicalSearchRepository`, `JdbcVectorSearchRepository`, and `HybridCandidateMerger` with wholly synthetic deterministic fixtures. The six release scenarios cover semantically identical User A/User B corpora; a deliberately stronger foreign perfect-vector candidate; lexical, vector, and hybrid isolation; forged foreign-only and mixed authorized/foreign MaterialVersion scopes; foreign Topic access through `BuildRetrievalScope`; inactive Topic and inactive MaterialTopicLink exclusion; deleted Material exclusion; historical/non-current MaterialVersion exclusion; inactive Chunk exclusion; node-restricted retrieval against a stronger sibling-node candidate; forged foreign-user DocumentNode scope; and empty-scope fail-closed behavior. Assertions explicitly verify authorized chunk/material/version/node identities and known forbidden IDs rather than relying only on result counts. The production authorization path remains server-owned: `BuildRetrievalScope` derives identity from `CurrentUser`, scope-source persistence requires active same-user Subject/Topic/link/Material/current-version relationships, and the lexical/vector repositories independently retain ownership, non-DELETED Material, active-current-version, active-Chunk, and authorized version/node predicates for defense in depth against manually forged scopes. Review confirmed those predicates are applied before lexical ordering/limit and before vector similarity ranking/limit, so foreign relevance cannot override authorization. User validation passed all 6 P4-13 tests, 13 lexical repository integration tests, 11 vector repository integration tests, 2 retrieval-scope repository integration tests, and all 11 architecture tests. `node scripts/validation/validate.mjs backend` returned **VERDICT PASS**; `mvnw.cmd -B -ntp clean verify` completed with **968 tests, 0 failures, 0 errors, and 9 skips**, the packaged backend build succeeded, and repository-root `git diff --check` passed. External implementation review at exact head `d80702528b994465dccd92e53b84eac54fbcbed0` returned **APPROVED** with no unresolved correctness, architecture, authorization, lifecycle-isolation, or P4-13 scope blocker. The mandatory independent `hippocampus-security-vulnerability-review` at the same exact head returned **SECURITY PASS**, with no unresolved Critical, High, or Medium finding; the review verified server-owned authorization, cross-user/BOLA resistance, authorization-before-ranking, forged-scope defense in depth, deleted/historical/inactive evidence exclusion, node-scope isolation, parameterized fixture SQL, fail-closed empty/foreign scopes, and absence of live AI/provider involvement. Exact-head GitHub Actions quality workflow #476 (`35451756411`) completed **SUCCESS** with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, and `phase3-gate` successful. The security job scanned exact PR range `3f168f9308b9efa678371828568dbcd840e24923..d80702528b994465dccd92e53b84eac54fbcbed0` using pinned Gitleaks v8.28.0: 2 commits / approximately 27.56 KB scanned with no leaks found; dependency review found no introduced High-or-higher vulnerable package and no denied package. P4-13 introduced no production retrieval change, migration, dependency, ranking/fusion modification, query expansion, reranking, provider behavior, API/controller, frontend behavior, or P4-14 implementation. Implementation PR #170 was merged into `main` with merge commit `96c2aa50ec1a3722b8d80a7a598a6f301dbc096f`. The expected zero-unauthorized-chunk result, automated release gate, required validation, external review, independent security gate, exact-head CI, merge, and Definition of Done are satisfied; P4-14 remains a separate Not Started Phase 4 gate task.
- **Notes / blockers:** *None*

## P4-14 — Phase 4 retrieval gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove source-grounded knowledge layer works without AI.
- **Build:** Run representative queries across anatomy/physiology exact/semantic/visual contexts and inspect EvidencePackages.
- **How it works:** No generative model involved.
- **Dependencies:** All P4
- **Tests / validation:** Golden metrics + source resolution.
- **Expected result:** Hippocampus can reliably find correct authorized evidence.
- **Definition of Done:** Gate evidence recorded.
- **Authority:** Documents 26
- **Evidence / link:** P4-14 implemented the final Phase 4 retrieval gate in implementation PR #172 at exact reviewed head `895feeec6126cfc360e1b6de75b6c07f2a0134b0`, adding `Phase4RetrievalGateIntegrationTests` and the durable GitHub Actions `phase4-gate` while making no production `src/main` change. The gate loads and seeds the existing deterministic Golden Retrieval Dataset v1 corpus and composes existing production Phase 4 boundaries through an authenticated synthetic owner: `BuildRetrievalScope`, `LexicalSearchRepository`, `VectorSearchRepository`, the active index generation, deterministic Golden query vectors, `HybridCandidateMerger`, `BuildEvidencePackage`, `MaterializeEvidenceSourceReferences`, and authenticated `ResolveSourceReference`. The representative Anatomy exact scenario uses Golden case `case-anatomy-exact-roots` / query `C5-T1 brachial plexus roots`; it verifies that only the declared Anatomy MaterialVersion is authorized, executes production lexical and pgvector retrieval, requires the expected Golden chunks within `primaryK=3`, verifies an expected-section hit and committed explicit-irrelevant-context behavior, builds a `RetrievalQuality.STRONG` EvidencePackage, proves every selected chunk remains allowed by the RetrievalScope with correct Material/MaterialVersion provenance, verifies package diagnostics against the selected hybrid candidates, materializes the package's canonical chunk SourceReferences, and resolves each reference through the authenticated materials-owned source-resolution path. The representative Physiology semantic scenario uses `case-physio-semantic-sa-node` / query `What is the heart's primary pacemaker?` and executes the same integrated path, requiring the expected SA-node evidence within primary K and verifying authorized Physiology evidence/provenance through canonical source resolution. The visual-context scenario uses `case-anatomy-mixed-radial-nerve` / query `radial nerve wrist extension`; after normal text retrieval remains the entry point, the fixture creates one deterministic synthetic `SUPPORTED` `ANATOMY_DIAGRAM` with caption `Synthetic radial nerve diagram` under the same authorized radial-nerve MaterialVersion/DocumentNode and links it to retrieved `chunk-radial-1` using the existing `NEARBY` relationship. `BuildEvidencePackage` must then include that linked visual, and the gate verifies its visual ID, Material, MaterialVersion, DocumentNode, type, interpretation status, linked chunk, retrieval diagnostics, VISUAL `EvidenceSourceReference`, canonical persisted SourceReference, and authenticated resolution alongside the corresponding CHUNK references. This intentionally validates linked visual context rather than inventing visual search or visual embeddings; Golden Retrieval v1's existing limitation that visual retrieval relevance is **NOT MEASURED** remains unchanged. P4-14 does not duplicate the complete Golden benchmark: `GoldenRetrievalEvaluationIntegrationTests` remains the authoritative all-case baseline/threshold suite, and no change was made to `dataset.json`, `corpus.json`, `baseline.json`, or `thresholds.json`. It likewise does not duplicate the P4-13 adversarial isolation suite; P4-13 remains a required validation input while P4-14 independently verifies that each representative scope contains only the expected authorized MaterialVersions. Required user validation passed `Phase4RetrievalGateIntegrationTests`, `GoldenRetrievalEvaluationIntegrationTests`, `SourceReferenceIntegrationTests`, `RagIsolationReleaseIntegrationTests`, and `HippocampusArchitectureTests`; `node scripts/validation/validate.mjs backend` returned **VERDICT PASS**, including broad backend `clean verify` and `git-diff-check`. External implementation review at exact head `895feeec6126cfc360e1b6de75b6c07f2a0134b0` returned **APPROVED**, with no unresolved correctness, architecture, EvidencePackage, source-provenance, authorization, Golden-baseline, phase-boundary, or CI-gate blocker. Exact-head GitHub Actions quality workflow #480 (`35455390804`) completed **SUCCESS** with `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, `phase3-gate`, and `phase4-gate` successful. The new `phase4-gate` uses `if: always()`, fails unless every prior quality/phase prerequisite is successful, checks out the exact implementation, uses the approved Temurin Java 25.0.4 runtime, and runs the isolated `Phase4RetrievalGateIntegrationTests` without unnecessarily duplicating full backend verification or installing the Phase 3 OCR runtime. The exact-head security job used pinned Gitleaks v8.28.0 against range `a7b9dcf0cea5b0c9c2bfaad426faa5b472dce87c..895feeec6126cfc360e1b6de75b6c07f2a0134b0`, scanning 1 commit / approximately 18.38 KB with no leaked secret found; dependency review found no introduced High-or-higher vulnerable package and no denied package. Implementation PR #172 was merged into `main` on 2026-09-19 as merge commit `56c8f7a75317b5ad84996b29af42d1650dc2ead6`. The mandatory independent `hippocampus-security-vulnerability-review` was then completed post-merge against the exact unchanged implementation head because the PR had been merged before that separate gate was run; its verdict is **SECURITY PASS**, with no unresolved Critical, High, or Medium finding and no manual-security-review requirement. The scoped adversarial review verified that the change adds only integration-test, CI, and tracker surface; exercises authenticated server-owned retrieval and source-reference authorization rather than bypassing it; keeps source material and synthetic visual content as data; uses parameterized fixture SQL; introduces no secret, dependency, migration, API, frontend, provider, prompt, AI-call, or production retrieval path; preserves P4-13's authorization-before-ranking and zero-leakage protections; and adds no Phase 5 behavior. P4-14 therefore introduces no production retrieval orchestration, lexical/vector ranking modification, hybrid-fusion tuning, reranking, query expansion, visual search, visual embeddings, AI provider behavior, prompt infrastructure, database schema, dependency, controller/API, frontend behavior, or Learning Engine behavior. The Expected Result and Definition of Done are satisfied: representative Anatomy, Physiology, and linked-visual contexts successfully traverse the completed authorized Phase 4 retrieval/evidence/provenance pipeline without generative AI; required validation, external review, independent security gate, exact-head CI, merge, and phase-level evidence are complete; Phase 4 Gate State is `PASS`; and Phase 5 may begin.
- **Notes / blockers:** *None*

# Phase 5 — AI Provider & Prompt Infrastructure

**Primary goal:** Gemini and Ollama execute the same typed tasks behind provider-independent routing and validation.

**Milestone:** M2 — Grounded Intelligence

**Implementation items:** 14

**Phase Gate State:** PASS

**Phase Gate Evidence:** P5-01 through P5-14 are Done, including the explicit P5-14 gate. PR #187 (`feat(ai): complete Phase 5 AI infrastructure`) merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`; its 73 focused AI/diagnostics/grounding tests, 11 architecture tests, `Phase5AiInfrastructureGateIntegrationTests`, broad backend validation, external implementation review, independent security review, and GitHub Actions quality run #521 (ID `35820969573`, including `phase5-gate`) passed. PR #189 (`fix(ai): enforce provider structured output schemas`) merged on 2026-09-23 as `3309c763899640b0328e7678145d1ca333e1e2a8`, with final quality workflow ID `35843773456` succeeding. Gemini live smoke ID `35839604263` and Ollama Cloud live smoke ID `35847284543` using the approved `gpt-oss:20b-cloud` model passed strict validated `EXPLANATION` structured output; failed earlier `gemma4:31b` attempts remain failures and are not counted as evidence. Provider output/schema and grounding boundaries remain strict and fail closed, authenticated source authorization remains intact, repair and fallback are bounded, and persisted diagnostics remain privacy-safe. No undocumented architectural deviation or Phase 6 behavior was introduced. Document 26 Phase 5 Exit Criteria are satisfied: a compatible AI task executes through Gemini or Ollama without domain code depending on the concrete provider. Milestone M2 — Grounded Intelligence is achieved.


## P5-01 — Define canonical AiTask contracts

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Standardize AI tasks before providers.
- **Build:** Create typed AiTaskRequest/ValidatedAiResult and task enums/contracts for explanation, question, evaluation, connection, application, repair.
- **How it works:** Canonical contract contains grounding/evidence/output schema.
- **Dependencies:** Phase 4 evidence package
- **Tests / validation:** Unit tests + JSON serialization tests for each task type.
- **Expected result:** All AI use cases speak one internal language.
- **Definition of Done:** Contracts stable and tested.
- **Authority:** Documents 10,12,19
- **Evidence / link:** Canonical provider-independent AI task contracts implemented under `backend/src/main/java/com/hippocampus/ai/domain/`, including `AiTaskRequest`, `ValidatedAiResult`, typed task input/output contracts, supported task enums, structured-output repair targeting, grounding/evidence consistency validation, structural invariants, and defensive immutable collection ownership. Focused `AiTaskContractsTests` validation passed with 8 tests, including JSON serialization coverage. External implementation review accepted with no unresolved blockers or undocumented architecture deviation. Independent security vulnerability review returned `SECURITY PASS`: 0 Critical, 0 High, 0 Medium, and 0 Low findings; no manual security review required. Exact-head GitHub Actions `quality` run #487 (ID `35553430686`) succeeded for implementation head `38d4c8d63bd68ec4331696621b4cef774791c512`; `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and applicable existing phase-gate jobs completed successfully. PR #174 (`P5-01: Define canonical AiTask contracts`) was accepted and merged into `main` on 2026-09-21. Merge commit: `5f51a3b63df1d9762d00f4aabdb2fbb1a54d86cc`. Expected behavior and Definition of Done are satisfied: all Phase 5 AI use cases now have the canonical provider-independent internal contract required by P5-01, while provider execution and later Phase 5 responsibilities remain outside this task.
- **Notes / blockers:** _None_

## P5-02 — Implement PromptTemplateRegistry

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Centralize versioned prompts.
- **Build:** Create registry for system + task templates with prompt ID/version and authority hierarchy.
- **How it works:** Feature code cannot embed arbitrary production prompts.
- **Dependencies:** AI contracts
- **Tests / validation:** Registry lookup/version tests.
- **Expected result:** Prompts are traceable and centrally managed.
- **Definition of Done:** No production prompt strings outside registry.
- **Authority:** Documents 12
- **Evidence / link:** Centralized provider-independent `PromptTemplateRegistry` implemented under `backend/src/main/java/com/hippocampus/ai/application/prompt/` with explicit immutable prompt identity/version metadata, the approved system/task authority hierarchy, exact task/version resolution, fail-closed handling for unknown, mismatched, and category-invalid prompt identities, and centrally owned V1 production templates for `HIPPOCAMPUS_SYSTEM_V1`, `EXPLANATION_V1`, `QUESTION_GENERATION_V1`, `RESPONSE_EVALUATION_V1`, `CONCEPT_CONNECTION_V1`, `CONTEXTUAL_APPLICATION_V1`, and `STRUCTURED_OUTPUT_REPAIR_V1`. `PromptTemplateRegistryTests` added focused lookup, task coverage, authority hierarchy, immutability, version-integrity, and SHA-256 prompt snapshot coverage; 11 focused tests passed. User-run focused/regression/architecture validation passed, repository backend validation passed, and `git diff --check` passed. External implementation review returned `APPROVED` with no unresolved correctness, architecture, scope, tracker, or undocumented architectural-deviation findings. Independent security vulnerability review returned `SECURITY PASS` for implementation head `80ea93447e3b8f40369f9a67558e24c35dfd059c`, with 0 Critical, 0 High, 0 Medium, and 0 Low findings and no manual security review required. Exact-head GitHub Actions `quality` run #491 (ID `35559876651`) completed successfully for `80ea93447e3b8f40369f9a67558e24c35dfd059c`; `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, `phase2-gate`, `phase3-gate`, and `phase4-gate` all succeeded. Implementation PR #176 (`P5-02: Implement PromptTemplateRegistry`) was merged into `main` on 2026-09-21. Merge commit: `8d4e5e64c42e0f83dc274fc02b1e5454d1a27f54`. Expected behavior and Definition of Done are satisfied: production prompts are centrally versioned and traceable, feature code does not independently own the P5-02 production prompt bodies, and P5-03/runtime context construction plus later Phase 5 provider responsibilities remain outside this task.
- **Notes / blockers:** _None_

## P5-03 — Implement PromptContextBuilder

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Control tokens and untrusted boundaries.
- **Build:** Build minimal learner/activity/evidence context with explicit SOURCE_CONTEXT and STUDENT_RESPONSE delimiters and output budget.
- **How it works:** Only task-relevant context is included.
- **Dependencies:** Prompt registry + RAG
- **Tests / validation:** Snapshot/token-budget/prompt-injection fixture tests.
- **Expected result:** Prompts stay bounded and preserve instruction hierarchy.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 12,22
- **Evidence / link:** Provider-independent canonical prompt-context construction implemented under `backend/src/main/java/com/hippocampus/ai/application/prompt/` in implementation PR [#179](https://github.com/KennethVier/hippocampus/pull/179). The implementation introduced immutable `PromptContext` retained-source provenance, caller-supplied `PromptTokenBudget`, the provider-neutral `PromptTokenCounter` seam, and `PromptContextBuilder` rendering canonical P5-01 `AiTaskRequest` values through the centralized P5-02 `PromptTemplateRegistry`. Context construction consumes only the already-authorized `EvidencePackage`; it does not perform retrieval or broaden RAG scope. The builder provides deterministic compact learner/activity serialization, ranked whole-source selection and exact-content deduplication, reserved output capacity, fail-closed mandatory-context handling, explicit `SOURCE_CONTEXT` and `STUDENT_RESPONSE` boundaries, delimiter escaping, and single-pass template substitution so source/student placeholder-like content cannot be promoted into trusted instructions. Structured-output repair schema ownership was corrected during external review: repair schemas are now derived by `PromptTemplateRegistry` from the canonical registered primary output contracts instead of being duplicated in `PromptContextBuilder`, preserving the active V1 prompt definitions and their SHA-256 regression snapshots. Focused tests cover all six canonical task types, deterministic prompt construction, token budgeting, learner/history reduction, source ranking/deduplication/provenance, mandatory-input overflow, minimal context, source/student/repair prompt-injection fixtures, and canonical repair-schema derivation. Required implementation validation was recorded before review, and the corrected exact implementation head `654f4c3091ba65c71fdef79428b8cd20beb940d1` passed GitHub Actions `quality` run #498 (ID `35605000500`), including `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, `phase2-gate`, `phase3-gate`, and `phase4-gate`. External implementation review returned `APPROVED` after the repair-schema ownership finding was remediated. Independent security vulnerability review returned `SECURITY PASS` for the final reviewed head with 0 Critical, 0 High, 0 Medium, and 0 Low findings and no manual security review required. PR #179 (`P5-03: Implement PromptContextBuilder`) was merged into `main` on 2026-09-21. Merge commit: `da60705bc7779f0060c2095112a2cdbd1eaf7296`. Expected behavior and Definition of Done are satisfied: prompt context is bounded, deterministic, source-traceable, preserves trusted instruction versus untrusted source/student-data boundaries, reserves output capacity, and remains provider-independent. Provider routing, Gemini/Ollama adapters, provider execution, output validation, source-reference validation, repair execution, fallback, and later Phase 5 responsibilities remain outside P5-03.
- **Notes / blockers:** _None_

## P5-04 — Implement ProviderRouter

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Select provider centrally.
- **Build:** Create routing policy using task support, evaluation status, availability, quota/rate state, cost/latency config.
- **How it works:** Learning/domain code never picks Gemini/Ollama.
- **Dependencies:** AI contracts
- **Tests / validation:** Unit route matrix tests.
- **Expected result:** Correct route/fallback selected deterministically.
- **Definition of Done:** Routing tests pass.
- **Authority:** Documents 10,19
- **Evidence / link:** Centralized deterministic provider routing implemented under `backend/src/main/java/com/hippocampus/ai/application/routing/` in implementation PR [#181](https://github.com/KennethVier/hippocampus/pull/181). The implementation introduced the application-owned `GEMINI` and `OLLAMA_CLOUD` provider identities, immutable `ProviderRoutingCandidate` and `ProviderRoute` contracts, configurable `COST_THEN_LATENCY` and `LATENCY_THEN_COST` routing policies, deterministic routing priority and provider/model tie-breaking, and fail-closed `ProviderRouteUnavailableException` handling. Route eligibility requires canonical task support, evaluation approval, current availability, available quota, and available rate-limit capacity. Provider selection contains no hard-coded Gemini/Ollama preference: application-supplied configuration may select either provider as primary. The highest-ranked eligible candidate becomes primary, while fallback is restricted to the highest-ranked eligible candidate from a different provider; alternate models from the same provider cannot masquerade as cross-provider fallback. Multiple configured models per provider remain supported. Candidate task sets are defensively copied, evaluation-approved tasks must be a subset of technically supported tasks, invalid model identifiers and negative routing ranks are rejected, and routing remains independent of input candidate ordering. `ProviderRouterTests` provide focused route-matrix coverage across all current canonical `AiTaskType` values, including `STRUCTURED_OUTPUT_REPAIR`, task/evaluation eligibility, availability, quota/rate-state exclusion, both configurable ranking strategies, provider-preference inversion, deterministic tie-breaking, cross-provider fallback, no-fallback behavior, fail-closed routing, defensive copying, and invalid configuration rejection. Agent-run focused validation passed with 14 `ProviderRouterTests`. Required user validation passed for `ProviderRouterTests`, `AiTaskContractsTests`, `HippocampusArchitectureTests`, broad backend validation, and `git diff --check`. The final reviewed implementation head `7a714d23d9cba0c9da51bff936dbb3586cb9060b` passed exact-head GitHub Actions `quality` run #502 (ID `35620113313`), including `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, `phase1-gate`, `phase2-gate`, `phase3-gate`, and `phase4-gate`. External implementation review returned `APPROVED`. Independent security vulnerability review returned `SECURITY PASS` with 0 Critical, 0 High, 0 Medium, and 0 Low findings and no manual security review required. The review confirmed that P5-04 introduces no provider HTTP execution, credential handling, externally reachable API surface, persistence, database access, new dependency, or additional authorization/RAG surface, and that unsupported, unevaluated, unavailable, quota-exhausted, or rate-limited candidates fail closed rather than being routed. PR #181 (`P5-04: Implement ProviderRouter`) was merged into `main` on 2026-09-21. Merge commit: `6de6da951b08e532ecd4a302316bad01c1f35b82`. Expected behavior and Definition of Done are satisfied: canonical AI tasks are routed centrally and deterministically without Learning/domain code selecting Gemini or Ollama. Gemini/Ollama provider adapters, provider execution, request management, retries/backoff, timeout/cancellation, output validation, source-reference validation, repair execution, fallback execution, usage diagnostics, and later Phase 5 responsibilities remain outside P5-04.
- **Notes / blockers:** _None_

## P5-05 — Implement GeminiProviderAdapter

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Connect Gemini server-side.
- **Build:** Use Spring AI Google GenAI integration; map canonical request, multimodal input where approved, structured outputs/errors/usage.
- **How it works:** Gemini SDK types remain internal.
- **Dependencies:** Provider router + secrets
- **Tests / validation:** Mock/contract + tiny live smoke test.
- **Expected result:** Gemini executes supported typed tasks.
- **Definition of Done:** Contract tests pass.
- **Authority:** Documents 17,19
- **Evidence / link:** Implemented the provider-neutral execution and streaming contracts and Spring AI Google GenAI adapter under `backend/src/main/java/com/hippocampus/ai/`, including route-selected model overrides, canonical system/task prompt mapping, JSON response mode, reserved output-token mapping, raw untrusted text-delta and terminal stream events, provider-reported usage, latency, typed safe failures, and disabled-by-default server-side credential configuration. PR #183 corrections add Spring AI streaming behind a provider-neutral callback contract (no Reactor or provider DTO leakage), explicitly configure one provider attempt with no application-level retry, classify Google GenAI SDK `ApiException` status codes safely from the cause chain, remove the divergent properties-level model default so model selection remains configuration/evaluation driven, and preserve downstream stream-consumer failures as non-provider failures instead of normalizing them to `ProviderExecutionException`. Second-correction focused agent validation passed: 4 `AiProviderAdapterContractTests` and 8 `GeminiProviderAdapterTests`, with 0 failures and 0 errors. User revalidation of the focused three-class command and the updated combined Gemini/Ollama live-smoke command both passed after the second correction. Final completion: External implementation review returned APPROVED with no
unresolved correctness, architecture, or scope findings. Independent
hippocampus-security-vulnerability-review returned SECURITY PASS with
0 Critical, 0 High, 0 Medium, and 0 Low findings and no manual security
review required. Final PR-head GitHub Actions quality run #510
(ID 35678940099) succeeded at
b4d13af0cbc9d67ed88625f4467e1b6a00059f30, including backend-quality,
frontend-quality, security, auth-e2e, phase1-gate, phase2-gate,
phase3-gate, and phase4-gate. PR #183
(P5-05/P5-06: Implement Gemini and Ollama Cloud provider adapters)
was merged into main on 2026-09-22. Merge commit:
61fed35e0e64c3d484f3f7b140b8d3797e1025f9.
Expected behavior and Definition of Done are satisfied. Gemini provider
execution and streaming remain behind the provider-neutral adapter boundary;
provider credentials remain server-side; provider output remains untrusted
for later P5-08 validation; and retry/backoff/fallback/request-management
behavior remains outside P5-05.
- **Notes / blockers:** _None_

## P5-06 — Implement OllamaCloudProviderAdapter

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Connect remote Ollama API.
- **Build:** Use server-side HTTPS bearer auth and map canonical request/stream/errors.
- **How it works:** No local Ollama assumption; provider-specific details stay internal.
- **Dependencies:** Provider router + secrets
- **Tests / validation:** Mock HTTP/contract + tiny live smoke.
- **Expected result:** Ollama API executes supported typed tasks.
- **Definition of Done:** Contract tests pass.
- **Authority:** Documents 10,17,19
- **Evidence / link:** Implemented the provider-neutral execution and streaming contracts and remote Ollama Cloud REST adapter under `backend/src/main/java/com/hippocampus/ai/`, including the HTTPS `/api/chat` integration, infrastructure-only bearer authentication, route-selected model and canonical system/task prompt mapping, structured JSON mode, raw untrusted output, provider-reported usage, latency, safe HTTP/network/response failure normalization, cloud-only URL validation, and disabled-by-default server-side credential configuration. PR #183 corrections add real Ollama NDJSON streaming with `stream=true`, incrementally normalize provider text deltas and terminal model/usage/finish metadata, keep provider DTOs and transport details inside infrastructure while exposing no Reactor type, preserve downstream stream-consumer failures as non-provider failures, and classify non-timeout `ResourceAccessException` transport failures as `PROVIDER_UNAVAILABLE` while retaining timeout classification for actual socket/HTTP timeouts. Second-correction focused agent validation passed: 4 `AiProviderAdapterContractTests` and 10 `OllamaCloudProviderAdapterTests`, with 0 failures and 0 errors. User revalidation of the focused three-class command and the updated combined Gemini/Ollama live-smoke command both passed after the second correction. Third-correction provider DTOs ignore documented unconsumed response and message metadata without exposing it through the application contract; realistic streaming fixtures cover `created_at`, message metadata, terminal duration metadata, preserved canonical deltas/completion metadata, and fail-closed malformed required content. Focused agent validation passed: 11 `OllamaCloudProviderAdapterTests`, with 0 failures and 0 errors. User Ollama Cloud live-smoke revalidation passed after the third correction:
OllamaCloudProviderLiveSmokeTests — 2 tests run, 0 failures, 0 errors,
0 skipped, BUILD SUCCESS, validating both synchronous execution and the
real streaming path against Ollama Cloud. Final completion: External implementation review returned APPROVED with no
unresolved correctness, architecture, or scope findings. Independent
hippocampus-security-vulnerability-review returned SECURITY PASS with
0 Critical, 0 High, 0 Medium, and 0 Low findings and no manual security
review required. Final Ollama Cloud live-smoke validation passed after the
final implementation correction: OllamaCloudProviderLiveSmokeTests —
2 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS, covering synchronous
execution and the real streaming path. Final PR-head GitHub Actions quality
run #510 (ID 35678940099) succeeded at
b4d13af0cbc9d67ed88625f4467e1b6a00059f30, including backend-quality,
frontend-quality, security, auth-e2e, phase1-gate, phase2-gate,
phase3-gate, and phase4-gate. PR #183
(P5-05/P5-06: Implement Gemini and Ollama Cloud provider adapters)
was merged into main on 2026-09-22. Merge commit:
61fed35e0e64c3d484f3f7b140b8d3797e1025f9.
Expected behavior and Definition of Done are satisfied. Ollama Cloud
synchronous and streaming execution remain behind the provider-neutral
adapter boundary; bearer credentials and provider DTOs remain
infrastructure-only; provider output remains untrusted; and P5-07+
request-management, retry/backoff, validation, repair, and fallback
responsibilities remain outside P5-06.
- **Notes / blockers:** _None_

## P5-07 — Implement AI Request Manager

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Bound concurrency and provider pressure.
- **Build:** Add per-provider concurrency gates, queue, timeouts, Retry-After/backoff, cancellation and circuit-breaker-like state.
- **How it works:** Interactive tasks get higher priority than background AI.
- **Dependencies:** Provider adapters
- **Tests / validation:** Concurrency/rate-limit/timeout tests.
- **Expected result:** Provider overload degrades predictably without flooding.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 10,19,24
- **Evidence / link:** Implemented an application-owned AI Request Manager around the existing pre-routed provider-adapter execution boundary. Gemini and Ollama Cloud have isolated configurable concurrency gates, bounded priority queues with FIFO behavior inside each priority, finite request deadlines, explicit cancellation, bounded retry/backoff for normalized transient availability failures, normalized `Retry-After` propagation and provider-local cooldown, and circuit open/half-open recovery behavior without cross-provider fallback. Logical timeout or cancellation interrupts provider work where possible but retains both physical capacity and provider-global logical admission until the invocation actually ends. Provider logical outstanding work is bounded by maximum concurrency plus maximum queued requests across running, queued, retry-waiting, and still-physical logically completed requests; internal retries reuse the original admission. HALF_OPEN recovery is owned by the exact designated probe request, so stale executions cannot close or reopen the recovery circuit. Externally influenced `Retry-After` parsing, cooldown calculation, deadline comparison, and scheduling use overflow-safe saturating behavior. Streaming uses the same managed capacity and is not retried after content delivery. Added low-cardinality Micrometer diagnostics and an in-memory provider-state snapshot without prompt, source, student-response, credential, raw-error, or user-identifier data. The SEC-001, SEC-002, and SEC-003 findings from the first independent security review were remediated and independently re-reviewed. Focused validation passed on 2026-09-22: 24 `AiRequestManagerTests`, 11 `GeminiProviderAdapterTests`, and 14 `OllamaCloudProviderAdapterTests`, for 49 tests with 0 failures, 0 errors, and 0 skipped; `git diff --check` passed. Refreshed user validation passed on 2026-09-22: the full Maven test run completed 1,080 tests with 0 failures, 0 errors, and 13 skipped; `node scripts/validation/validate.mjs backend` passed `backend-clean-verify` and `git-diff-check`. External implementation review returned `APPROVED` with no unresolved correctness, architecture, or scope findings. Independent `hippocampus-security-vulnerability-review` returned `SECURITY PASS` with no unresolved blocking security findings and no manual security review required. Final PR-head GitHub Actions quality run #517 (ID `35743551984`) succeeded at reviewed head `1411772245030465a35fd9d39b6e170a852fcf99`, including `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, `phase3-gate`, and `phase4-gate`. PR #185 (`P5-07: Implement AI Request Manager`) was merged into `main` on 2026-09-22. Merge commit: `70ff3fb70309f2bb9ab2c45891e41e95b3c66776`. Post-merge GitHub Actions quality run #518 (ID `35745209444`) succeeded on merge commit `70ff3fb70309f2bb9ab2c45891e41e95b3c66776`, confirming the merged state on `main`. Expected bounded-provider-pressure behavior and the P5-07 Definition of Done are satisfied. No dependency, persistence, API/controller, Learning Engine, Study Mission, frontend, fallback, output-validation, source-validation, structured-repair, or persisted-diagnostics work was introduced; P5-08+ remain unchanged. No ADR, new infrastructure, or known undocumented architecture deviation is required.
- **Notes / blockers:** _None_

## P5-08 — Implement output schema validation

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Keep provider output untrusted.
- **Build:** Parse structured output, validate enums/business constraints and required fields before returning ValidatedAiResult.
- **How it works:** Invalid output cannot mutate learning state.
- **Dependencies:** AI contracts
- **Tests / validation:** Malformed/missing/extra-field tests.
- **Expected result:** Only valid typed results cross AI boundary.
- **Definition of Done:** Validation suite passes.
- **Authority:** Documents 10,12,22
- **Evidence / link:** PR #187 implemented strict validation for every canonical output contract. Malformed JSON and missing, extra, wrong-type, or domain-invalid fields are rejected, and provider output remains untrusted until it crosses the authoritative `AiOutputValidator` application boundary. Focused validation, broad backend validation, architecture validation, external implementation review (`APPROVED`), independent security review (`SECURITY PASS`), and GitHub Actions quality run #521 (ID `35820969573`) passed before PR #187 merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`. PR #189 then corrected provider-side structured-output enforcement without weakening application validation and merged on 2026-09-23 as `3309c763899640b0328e7678145d1ca333e1e2a8`; final quality workflow ID `35843773456` succeeded. Strict validated `EXPLANATION` output also passed Gemini live smoke ID `35839604263` and Ollama Cloud live smoke ID `35847284543` using `gpt-oss:20b-cloud`. No Markdown stripping, arbitrary JSON extraction, malformed-output acceptance, or unresolved blocker remains.
- **Notes / blockers:** _None_

## P5-09 — Implement source-reference validation

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent fabricated citations.
- **Build:** Validate provider-returned source IDs are subset of supplied EvidencePackage and still authorized/active.
- **How it works:** Forgery causes AI_GROUNDING_FAILURE or repair path.
- **Dependencies:** Output validation + RAG
- **Tests / validation:** Fabricated/cross-user/inactive reference tests.
- **Expected result:** AI cannot invent accepted citations.
- **Definition of Done:** Security tests pass.
- **Authority:** Documents 22,25
- **Evidence / link:** PR #187 restricted provider-returned references to the exact sources in the immutable `PromptContext` and required current authenticated authorization plus active-source validation before acceptance. Fabricated, cross-user, inactive, and stale references fail closed; authenticated identity is captured before asynchronous execution so later validation cannot lose or substitute the caller context. Focused grounding/security tests, broad backend and architecture validation, external implementation review (`APPROVED`), independent security review (`SECURITY PASS`), and GitHub Actions quality run #521 (ID `35820969573`) passed. PR #187 merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`; no unresolved blocker remains.
- **Notes / blockers:** _None_

## P5-10 — Implement bounded repair/retry

- **Workstream:** AI
- **Priority:** Should
- **Status:** Done
- **Goal:** Recover format errors without loops.
- **Build:** Allow one/few configured structured-output repair attempts using same task/evidence/policy.
- **How it works:** Do not retry safety/authorization failures as availability errors.
- **Dependencies:** Validation
- **Tests / validation:** Repair success/failure tests.
- **Expected result:** Malformed provider output either safely repairs or fails transparently.
- **Definition of Done:** Bounded behavior verified.
- **Authority:** Documents 12,19
- **Evidence / link:** PR #187 implemented at most one structured-output repair attempt, triggered only by schema validation failure and preserving the same provider, model, task, immutable evidence, grounding rules, and canonical output contract. Repair cannot recurse, and grounding, authorization, cancellation, provider, or application failures cannot enter or abuse the repair path. Focused repair/failure tests, broad backend and architecture validation, external implementation review (`APPROVED`), independent security review (`SECURITY PASS`), and GitHub Actions quality run #521 (ID `35820969573`) passed. PR #187 merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`; no unresolved blocker remains.
- **Notes / blockers:** _None_

## P5-11 — Implement fallback orchestration

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Preserve contract across providers.
- **Build:** On eligible provider availability failure, route same canonical task/evidence/grounding/schema to approved fallback.
- **How it works:** Fallback cannot broaden context or weaken policy.
- **Dependencies:** Router/adapters
- **Tests / validation:** Primary timeout/rate-limit/fallback tests.
- **Expected result:** Fallback works invisibly when contract-compatible.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 10,22
- **Evidence / link:** PR #187 implemented at most one approved cross-provider fallback for normalized provider-unavailable, rate-limit, quota, or timeout failures. Fallback preserves the immutable canonical task, evidence, grounding, and output contract; schema, grounding, authorization, and other ineligible failures cannot trigger it. Fallback telemetry is bounded and records the actual execution path. Focused fallback/eligibility/context-preservation tests, broad backend and architecture validation, external implementation review (`APPROVED`), independent security review (`SECURITY PASS`), and GitHub Actions quality run #521 (ID `35820969573`) passed. PR #187 merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`; no unresolved blocker remains.
- **Notes / blockers:** _None_

## P5-12 — Persist AI request/usage diagnostics

- **Workstream:** Observability
- **Priority:** Must
- **Status:** Done
- **Goal:** Measure quality/cost without content leakage.
- **Build:** Write ai_request_records/provider_usage_records with provider/model/task/prompt/tokens/latency/status/fallback.
- **How it works:** Do not persist full prompts by default.
- **Dependencies:** AI execution
- **Tests / validation:** DB/ privacy tests.
- **Expected result:** Operations can compare providers safely.
- **Definition of Done:** Telemetry verified.
- **Authority:** Documents 18,24
- **Evidence / link:** PR #187 added Flyway V19 and PostgreSQL-backed `ai_request_records` and `provider_usage_records`. Records contain privacy-safe operational metadata only: no full prompt, source text, student response, or raw model response is persisted. Physical provider invocation counts are recorded accurately, with zero provider-usage rows when no physical invocation occurs. Persistence uses short atomic database transactions outside provider/network execution. PostgreSQL integration and privacy tests, broad backend and architecture validation, external implementation review (`APPROVED`), independent security review (`SECURITY PASS`), and GitHub Actions quality run #521 (ID `35820969573`) passed. PR #187 merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`; no unresolved blocker remains.
- **Notes / blockers:** _None_

## P5-13 — Create provider contract and prompt regression suite

- **Workstream:** Testing
- **Priority:** Must
- **Status:** Done
- **Goal:** Make AI integration stable.
- **Build:** Shared tests run against fake provider adapters; small scheduled live smoke set; prompt snapshots/golden schema cases.
- **How it works:** PR CI avoids unnecessary quota.
- **Dependencies:** All AI infra
- **Tests / validation:** CI/scheduled suite.
- **Expected result:** Provider changes do not silently break contracts.
- **Definition of Done:** Suites documented and green.
- **Authority:** Documents 25
- **Evidence / link:** PR #187 added shared Gemini/Ollama provider contract tests and a deterministic prompt regression suite covering all approved task contracts plus structured repair. Live smoke validation is separated from ordinary PR quota use. Gemini live smoke ID `35839604263` passed strict validated `EXPLANATION` output. Ollama Cloud live smoke ID `35847284543` passed the same contract with the final approved model `gpt-oss:20b-cloud`; earlier `gemma4:31b` failures were correctly rejected for Markdown-fenced, non-schema-compliant output and are not recorded as passes. The 73 focused AI/diagnostics/grounding tests, 11 architecture tests, external implementation review (`APPROVED`), independent security review (`SECURITY PASS`), and GitHub Actions quality run #521 (ID `35820969573`) passed. PR #187 merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`; PR #189's provider structured-output correction merged as `3309c763899640b0328e7678145d1ca333e1e2a8`, and final quality workflow ID `35843773456` succeeded. No unresolved blocker remains.
- **Notes / blockers:** _None_

## P5-14 — Phase 5 AI infrastructure gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove provider abstraction works independently of Learning Engine.
- **Build:** Execute same supported task via Gemini and Ollama; simulate primary failure and verify fallback/validation/telemetry.
- **How it works:** RAG evidence remains identical.
- **Dependencies:** All P5
- **Tests / validation:** Contract + live smoke + fallback.
- **Expected result:** Provider can change without domain rewrite.
- **Definition of Done:** Gate evidence recorded.
- **Authority:** Documents 26
- **Evidence / link:** `Phase5AiInfrastructureGateIntegrationTests` proves the canonical provider-independent execution path from prompt registry/context through router, request manager, provider, schema/source validation, bounded repair/fallback, and PostgreSQL diagnostics. The deterministic gate verifies that fallback preserves the same immutable evidence/context, fabricated references fail closed, and no database transaction spans provider calls. The gate test, 73 focused AI/diagnostics/grounding tests, 11 architecture tests, and broad backend validation passed; GitHub Actions quality run #521 (ID `35820969573`) passed `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, `phase1-gate`, `phase2-gate`, `phase3-gate`, `phase4-gate`, and `phase5-gate`. Gemini live smoke ID `35839604263` and Ollama Cloud live smoke ID `35847284543` with `gpt-oss:20b-cloud` passed. External implementation review returned `APPROVED`, independent security review returned `SECURITY PASS`, PR #187 merged on 2026-09-23 as `4e4d7034029963f610605f9b806d7de801ee6acb`, and corrective PR #189 merged as `3309c763899640b0328e7678145d1ca333e1e2a8` with final quality workflow ID `35843773456` succeeding. The Definition of Done and Document 26 Phase 5 Exit Criteria are satisfied, with no unresolved blocker, undocumented architectural deviation, or Phase 6 behavior introduced.
- **Notes / blockers:** _None_

# Phase 6 — AI Learning Engine

**Primary goal:** Deterministic Learning Engine selects appropriate next pedagogical action without LLM authority.

**Implementation items:** 14

**Phase Gate State:** PASS

**Phase Gate Evidence:** P6-01 through P6-14 are Done. The deterministic Learning Engine is application-owned and provider-independent: P6-12 provides the 629-scenario regression suite, P6-13 verifies that the Learning Engine/domain cannot depend on provider or framework infrastructure, and P6-14 provides the curated 10-case action-and-rationale exit gate. Combined focused deterministic validation passed 639/639. PR #200 merged as `b8d3729ddebfb0a42e7e45104fd629d6ab974b85`; quality #560 (workflow run `36399202092`) succeeded, including `phase6-gate`. External implementation review returned `APPROVED`, and independent security review returned `SECURITY PASS`. No unresolved blocker or undocumented architecture deviation remains. The Document 26 Phase 6 Exit Criterion is satisfied: deterministic student evidence and mission state select an appropriate `NextLearningAction` without outsourcing pedagogical control to an LLM. Phase 6 — AI Learning Engine satisfies its exit criteria and is PASS.

## P6-01 — Define LearningState model

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Represent only evidence needed for pedagogical decisions.
- **Build:** Create immutable domain view of mission state, evidence dimensions, source capability, time context and history.
- **How it works:** No provider DTOs or UI state inside.
- **Dependencies:** P1-P5 domain foundations
- **Tests / validation:** Pure unit tests.
- **Expected result:** Learning Engine receives deterministic input.
- **Definition of Done:** Model stable and provider-free.
- **Authority:** Documents 11,19
- **Evidence / link:** PR #191 implemented the immutable, framework/provider-independent `LearningState` covering mission lifecycle, learning stage/evidence, source readiness, study-time context, recent activity, and objective/concept identity. Final reviewed head `b48ecd26253c0ec7ff1e67322ee0bfb34fb29bb9` merged on 2026-09-23 as `7600e320c6220860cbb73df0dba752f8eb917b72`; GitHub Actions quality #534 (run `35853378252`) succeeded, external implementation review returned `APPROVED`, and independent security review returned `SECURITY PASS`.
- **Notes / blockers:** _None_

## P6-02 — Define NextLearningAction model

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Make engine outputs explicit.
- **Build:** Create typed actions: UNDERSTAND, RETRIEVE, CONNECT, APPLY, FEEDBACK/REFLECT/COMPLETE as approved with objective/difficulty/rationale/AI requirement.
- **How it works:** Application layer interprets action.
- **Dependencies:** LearningState
- **Tests / validation:** Unit serialization/equality tests.
- **Expected result:** No raw prompt text returned by engine.
- **Definition of Done:** Action model tested.
- **Authority:** Documents 11,19
- **Evidence / link:** PR #191 implemented immutable typed `NextLearningAction` values for UNDERSTAND, RETRIEVE, CONNECT, APPLY, FEEDBACK, REFLECT, and COMPLETE with objective, concept target, difficulty, rationale code, and AI requirement, without raw prompt/provider/UI state. Final reviewed head `b48ecd26253c0ec7ff1e67322ee0bfb34fb29bb9` merged on 2026-09-23 as `7600e320c6220860cbb73df0dba752f8eb917b72`; GitHub Actions quality #534 (run `35853378252`) succeeded, external implementation review returned `APPROVED`, and independent security review returned `SECURITY PASS`.
- **Notes / blockers:** _None_

## P6-03 — Implement mission state machine policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Protect valid progression lifecycle.
- **Build:** Implement planned/active/paused/completed/stopped transitions and validation.
- **How it works:** Completion does not imply mastery.
- **Dependencies:** Learning models
- **Tests / validation:** All valid/invalid transition unit tests.
- **Expected result:** Illegal transitions rejected deterministically.
- **Definition of Done:** State suite passes.
- **Authority:** Documents 11,18
- **Evidence / link:** Mission lifecycle transition policy and deterministic illegal-transition rejection were implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after the composition correction in PR #195 (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 (run `36335971320`) and #549 (run `36369402886`) succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-04 — Implement understand→retrieve policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Move from explanation to active recall appropriately.
- **Build:** Define conditions for explanation then retrieval, respecting time/source capability and existing evidence.
- **How it works:** Engine chooses action, AI only generates content later.
- **Dependencies:** LearningState
- **Tests / validation:** Table-driven policy tests.
- **Expected result:** Weak/insufficient knowledge gets appropriate understanding/retrieval.
- **Definition of Done:** Cases pass.
- **Authority:** Documents 03,11
- **Evidence / link:** Deterministic understand→retrieve selection using evidence, time, and source capability was implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after PR #195's final composition correction (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 and #549 succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-05 — Implement connection policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Require relational learning when appropriate.
- **Build:** Select CONNECT activities after basic understanding/retrieval when concept relationships matter.
- **How it works:** Uses evidence not learning-style labels.
- **Dependencies:** Evidence state
- **Tests / validation:** Scenario tests.
- **Expected result:** Connections appear at appropriate stage.
- **Definition of Done:** Policy tests pass.
- **Authority:** Documents 03,11
- **Evidence / link:** Evidence-driven CONNECT selection was implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after PR #195's final composition correction (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 and #549 succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-06 — Implement application/scenario policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Introduce practical medical application with scaffolding.
- **Build:** Choose APPLY when prerequisites are adequate; reduce difficulty or return to UNDERSTAND/RETRIEVE after weak performance.
- **How it works:** Early students get educational scenarios, not clinical autonomy.
- **Dependencies:** Evidence + objectives
- **Tests / validation:** Weak/strong application cases.
- **Expected result:** Appropriate application practice selected.
- **Definition of Done:** Policy suite passes.
- **Authority:** Documents 03,11
- **Evidence / link:** APPLY selection, difficulty reduction, and weak-performance fallback were implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after PR #195's final composition correction (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 and #549 succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-07 — Implement time-aware mission policy

- **Workstream:** Domain
- **Priority:** Should
- **Status:** Done
- **Goal:** Fit learning sequence to available study time.
- **Build:** Use available_time and activity estimates to select bounded next actions/complete gracefully.
- **How it works:** Timer does not equal mastery.
- **Dependencies:** Mission context
- **Tests / validation:** 5/15/30-minute cases.
- **Expected result:** Mission remains coherent within time limit.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 06,11
- **Evidence / link:** Bounded action selection for available study time and graceful completion were implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after PR #195's final composition correction (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 and #549 succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-08 — Implement scaffolding policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Respond to difficulty without giving answers immediately.
- **Build:** Define retry → hint → simpler explanation/prerequisite → reattempt behavior.
- **How it works:** Scaffolding is deterministic; wording may use AI.
- **Dependencies:** Attempt history
- **Tests / validation:** Table-driven incorrect/partial cases.
- **Expected result:** Student receives progressively useful support.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 03,11
- **Evidence / link:** Deterministic retry→hint→simpler/prerequisite→reattempt scaffolding was implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after PR #195's final composition correction (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 and #549 succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-09 — Implement anti-repetition policy

- **Workstream:** Domain
- **Priority:** Should
- **Status:** Done
- **Goal:** Avoid mechanically repeating same question/activity.
- **Build:** Track recent activity/concept/template history and exclude unnecessary repeats while allowing deliberate spaced review.
- **How it works:** No random repetition by provider.
- **Dependencies:** History
- **Tests / validation:** Repeat-history unit tests.
- **Expected result:** Learning variety remains purposeful.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 11
- **Evidence / link:** History-based duplicate prevention was implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, and restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`). PR #195 corrected the restored composition so anti-repetition still prevents duplicate RETRIEVE/APPLY practice while preserving FEEDBACK, REFLECT, and COMPLETE instead of replacing closure with `REFLECT / ACCIDENTAL_REPEAT_AVOIDED`; it merged as `d31f18b9583836e6c475fce03d6f0675b6d5c9e3` after quality #549 (run `36369402886`) succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-10 — Implement source-capability policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Never request unsupported activity types.
- **Build:** Use material capabilities/quality to avoid visual/source-strict tasks when unavailable or poor.
- **How it works:** RAG/ingestion limitations feed engine.
- **Dependencies:** Material capability
- **Tests / validation:** No-visual/limited-OCR/no-evidence cases.
- **Expected result:** Engine picks safe alternative or signals limitation.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 11,21
- **Evidence / link:** Source capability/readiness constraints and safe unsupported-activity fallback were implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after PR #195's final composition correction (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 and #549 succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-11 — Implement AI/RAG failure policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Define pedagogical fallback when dependencies fail.
- **Build:** Map RAG LIMITED/INSUFFICIENT/FAILED and AI unavailable to reuse/source-only/retry/pause actions where appropriate.
- **How it works:** Failure is explicit, never hidden as empty context.
- **Dependencies:** RAG/AI result types
- **Tests / validation:** Failure matrix tests.
- **Expected result:** Mission degrades safely.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 11,19
- **Evidence / link:** Explicit RAG LIMITED/INSUFFICIENT/FAILED and AI-unavailable pedagogical fallback was implemented in PR #192 (`c83fff36f2edf0ec689ce6633bd03d7aea1c5fc0`), reverted by PR #193, restored by PR #194 (`d638c638847fc64884dd92cd89fd0bd2dffcb716`, merge `4709bceddd7aaff19dbdc8c0acd13a7603a27726`), and retained after PR #195's final composition correction (`8148340a520e3c3e150a262ec90417d87cffe39a`, merge `d31f18b9583836e6c475fce03d6f0675b6d5c9e3`). Quality #547 and #549 succeeded. External aggregate implementation review on 2026-09-28: APPROVED. Independent security review on 2026-09-28: SECURITY PASS.
- **Notes / blockers:** _None_

## P6-12 — Create Learning Engine scenario suite

- **Workstream:** Testing
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove pedagogy deterministically.
- **Build:** Build table-driven scenarios across evidence dimensions, time, misconceptions, source quality and history.
- **How it works:** No live AI needed.
- **Dependencies:** Engine policies
- **Tests / validation:** Hundreds of deterministic cases where practical.
- **Expected result:** Changes reveal pedagogical regressions.
- **Definition of Done:** Suite green and versioned.
- **Authority:** Documents 11,25
- **Evidence / link:** Deterministic table-driven Learning Engine scenario suite added with 629 scenarios covering
  evidence progression, lifecycle precedence, time constraints, source/visual capability, repeated difficulty/history,
  anti-repetition, protected closure actions, and AI/RAG failures. The suite exposed a P6-05/P6-06 composition defect
  where adequate connection evidence bypassed `ApplicationPolicy`; `ConnectionPolicy` was corrected to yield after
  adequate connection evidence so `ApplicationPolicy` owns APPLY/FEEDBACK progression. `ConnectionPolicyTests`: 3/3
  PASS. `LearningEngineScenarioTests`: 629/629 PASS. `git diff --check`: PASS. External implementation review:
  APPROVED. Independent security review: SECURITY PASS. PR #198 merged as
  `c58519e1e9bd6856006f992070e570c0f0f171ae`. Quality #555 (workflow run ID `36379764371`) completed with
  `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` through `phase5-gate` all
  successful. Final external implementation review: APPROVED. Independent security review: SECURITY PASS. Blockers:
  None.
- **Notes / blockers:** _None_

## P6-13 — Verify Learning Engine provider independence

- **Workstream:** Architecture
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent AI authority drift.
- **Build:** ArchUnit rules block learning.domain dependencies on ai.infrastructure, Spring MVC/JPA/provider SDKs.
- **How it works:** Engine may depend only on domain/ports/value types.
- **Dependencies:** Architecture tests
- **Tests / validation:** Intentional violation check.
- **Expected result:** Learning Engine remains pure/testable.
- **Definition of Done:** CI rule active.
- **Authority:** Documents 19,25
- **Evidence / link:** The existing `DOMAIN_INDEPENDENCE_RULE` applies to `learning.domain` and blocks domain
  dependencies on infrastructure, Spring, JPA, `java.sql`, `java.net.http`, and the Gemini SDK. The initial clean
  targeted architecture test passed. A temporary intentional `learning.domain` violation probe referencing
  `GeminiProviderConfiguration`, `jakarta.persistence.EntityManager`, and `com.google.genai.Client` was introduced;
  the targeted architecture test correctly failed with three ArchUnit violations identifying that probe. The probe
  was removed completely, and the same targeted architecture test passed after removal. The existing architecture
  rule remains CI-active through `backend-quality`. No production/runtime architecture change or new dependency was
  required, and no P6-14 work was performed. PR #199 merged as
  `ab1261904354b465ec721817b134ec0076c5badc`. Quality #558 (workflow run `36392160863`) completed with
  `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` through `phase5-gate` all
  successful. External implementation review: APPROVED. Independent scoped security review: SECURITY PASS. Blocker:
  None.
- **Notes / blockers:** _None_

## P6-14 — Phase 6 Learning Engine gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove Hippocampus can decide next action without LLM.
- **Build:** Feed representative student states and review expected actions/rationales.
- **How it works:** No provider calls occur.
- **Dependencies:** All P6
- **Tests / validation:** Deterministic scenario suite.
- **Expected result:** Pedagogical sequencing is application-owned.
- **Definition of Done:** Gate evidence recorded.
- **Authority:** Documents 26
- **Evidence / link:** Added `Phase6LearningEngineGateTests`, a curated deterministic suite of representative
  `LearningState` inputs that directly constructs `LearningEngine` and verifies each expected `LearningActionType`
  and rationale code. The gate covers lifecycle precedence, understand/retrieve/connection/application progression,
  the corrected P6-05/P6-06 APPLY/FEEDBACK composition path, strict-source limitation, time-bounded completion,
  corrective retry, and reflection. It runs without Spring, providers, HTTP, persistence, a database, or provider
  secrets/calls. The P6-12 `LearningEngineScenarioTests` matrix remains unchanged; focused validation passed the 10
  curated P6-14 cases and all 629 P6-12 scenarios. Added the `phase6-gate` workflow job, which requires successful
  `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and `phase1-gate` through `phase5-gate`, then runs
  the curated gate plus the 629-scenario regression suite. No production-domain change, new dependency, provider
  execution, or architecture deviation was introduced. Blockers: None.
  Final completion: PR #200 merged after review of head `5d13c157508d56e6f76e902f9c333fcaecf23d71`
  as `b8d3729ddebfb0a42e7e45104fd629d6ab974b85`. Quality #560 (workflow run `36399202092`) completed with
  `backend-quality`, `frontend-quality`, `security`, `auth-e2e`, and `phase1-gate` through `phase6-gate` all
  successful; focused deterministic validation passed 10 P6-14 gate tests plus 629 P6-12 scenarios (639/639).
  External implementation review: APPROVED. Independent security review: SECURITY PASS. Definition of Done:
  satisfied. Blockers: None.
- **Notes / blockers:** _None_

# Phase 7 — Study Missions

**Primary goal:** Student completes a full source-grounded Study Mission from explanation through application/feedback.

**Milestone:** M3 — First Hippocampus

**Implementation items:** 14


## P7-01 — Create StudyMission/LearningObjective/LearningActivity schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Persist complete mission plan and current activity.
- **Build:** Implement tables/entities/repos and mission_materials/source links as Doc 18.
- **How it works:** Mission freezes material versions.
- **Dependencies:** P2-P6
- **Tests / validation:** Migration/FK/version tests.
- **Expected result:** Mission can be resumed reproducibly.
- **Definition of Done:** Schema tests pass.
- **Authority:** Documents 18
- **Evidence / link:** P7-01 introduced Flyway V20 (`V20__create_study_mission_foundation.sql`) and the learning-owned Study Mission domain/port/JPA persistence foundation. V20 creates `study_missions`, corrected UUID-identified `mission_materials`, `learning_objectives`, `learning_activities`, and `activity_source_references`, plus the schema-only `generated_artifacts` prerequisite required by the authoritative nullable LearningActivity foreign key; no GeneratedArtifact domain behavior, repository, or use case was added. Mission source scope supports canonical whole-version rows with nullable `document_node_id` and node-scoped rows, enforces same-Material MaterialVersion and same-version DocumentNode relationships, and retains the frozen MaterialVersion after a newer version becomes active. Composite constraints enforce same-mission objective/activity and current-activity integrity. The repository load path requires both mission ID and authoritative owner ID. Focused PostgreSQL/Testcontainers validation passed 21 tests with 0 failures/errors/skips: 5 StudyMission persistence migration/FK/version scenarios, 5 Flyway migration regression tests including fresh V20/idempotency and exact table inventory, and all 11 architecture tests. No P7-02+ behavior, API/controller, AI/RAG execution, new dependency, or undocumented architecture deviation was introduced.
- **Notes / blockers:** Merged via PR #203 (merge SHA `564fe6ca322f229409304766b1bc42356f634f3c`). Implementation and focused schema/persistence validation complete. External implementation review and independent security review remain unrecorded; P7-01 is not Done.

## P7-02 — Create StudentAttempt schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Keep immutable attempt history.
- **Build:** Persist attempt_number, response payload/text, evaluation status/artifact references.
- **How it works:** Retries create new rows, never overwrite prior attempt.
- **Dependencies:** Activities
- **Tests / validation:** Uniqueness/ordering tests.
- **Expected result:** Attempt history is traceable.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 18
- **Evidence / link:** Added Flyway V21 (`V21__create_student_attempts.sql`) and the progress-owned, framework-independent `StudentAttempt` domain model, append-only repository port, and JDBC persistence adapter. The schema preserves immutable attempt history with positive per-activity attempt numbering, restrictive foreign keys, nullable response/evaluation artifact fields, and a unique `(learning_activity_id, attempt_number)` constraint. Append authorization resolves ownership through LearningActivity and StudyMission, and history reads are owner-scoped and ordered by attempt number. User-reported focused validation passed for `StudentAttemptPersistenceIntegrationTests`, `FlywayMigrationApplicationTests`, and `HippocampusArchitectureTests`. No P7-03+ behavior, API/controller, evaluation workflow, evidence update, provider/RAG call, new dependency, or undocumented architecture deviation was introduced.
- **Notes / blockers:** Merged via PR #204 (merge SHA `ba1cee53c21b3a5e5803962797e0fe049e063a37`). Implementation and focused persistence validation complete. External implementation review and independent security review remain unrecorded; P7-02 is not Done.

## P7-03 — Implement StartStudyMissionUseCase

- **Workstream:** Application
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Create bounded mission from topic, time and sources.
- **Build:** Validate ownership/readiness, freeze allowed material versions, derive objectives/initial state and first LearningEngine action.
- **How it works:** RAG/AI called only if first action needs content.
- **Dependencies:** Mission schema + engine
- **Tests / validation:** Use-case tests with ready/partial/no-source states.
- **Expected result:** Starting a mission yields first valid activity or clear limitation.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 19
- **Evidence / link:** Focused validation passed: `StartStudyMissionUseCaseTests`, `StudyMissionSourceCatalogIntegrationTests`, and `HippocampusArchitectureTests` — 21 tests, 0 failures, 0 errors, 0 skipped; Maven `BUILD SUCCESS` (2026-09-29).
- **Notes / blockers:** Merged via PR #205 (merge SHA `429668941e6f2177219578a0c750fa59cf1cb994`). Implementation and focused validation complete. External implementation review and independent security review remain unrecorded; P7-03 is not Done.

## P7-04 — Implement activity materialization

- **Workstream:** Application
- **Priority:** Must
- **Status:** Done
- **Goal:** Turn NextLearningAction into concrete activity.
- **Build:** For deterministic actions create directly; for AI tasks retrieve EvidencePackage, execute typed task, validate, persist artifact/activity/source refs.
- **How it works:** Engine decides kind; AI creates bounded content.
- **Dependencies:** RAG + AI + mission
- **Tests / validation:** Integration tests by activity type.
- **Expected result:** Activity content is grounded and typed.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 11,18,19; ADR-0006
- **Evidence / link:** PR #207; merge SHA `c402222c8e7adb5731b678c40ec69565ce4c8a46`; merged 2026-09-29. ADR-0006 implemented. V22 preserves generated-artifact provenance and V23 adds durable represented action, question intent, and template signature metadata. Learning Engine reuse emits the exact compatible LearningActivity identity; materialization resolves that identity, reconstructs represented actions, rejects required/visual empty evidence before AI, and rejects deleted or unauthorized source provenance. Final focused validation passed: `NextLearningActionTests`, `AiRagFailurePolicyTests`, `UnderstandRetrievePolicyTests`, `ApplicationPolicyTests`, `LearningEngineTests`, `LearningEngineScenarioTests`, `Phase6LearningEngineGateTests`, `MaterializeLearningActivityUseCaseTests`, `ActivityMaterializationPersistenceIntegrationTests`, `FlywayMigrationApplicationTests`, and `HippocampusArchitectureTests` — 722 tests, 0 failures, 0 errors, 0 skipped; Maven `BUILD SUCCESS`; `HippocampusArchitectureTests` passed; `git diff --check` passed. General external implementation review: **APPROVED**. Independent security review: **SECURITY PASS** (2026-09-29).
- **Notes / blockers:** _None_

## P7-05 — Implement SubmitActivityResponseUseCase

- **Workstream:** Application
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Process student answer safely.
- **Build:** Persist/prepare attempt, evaluate deterministically or via AI, validate result, generate evidence event later, ask engine for next action, persist state in short transactions.
- **How it works:** No DB transaction held across long provider call.
- **Dependencies:** Activities + AI
- **Tests / validation:** Correct/partial/invalid/timeout/stale-state tests.
- **Expected result:** Answer leads to validated feedback and next action without duplicate state.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 19
- **Evidence / link:** Implemented the response-submission application flow with owner-scoped attempt preparation, evaluation outside database transactions, validated result persistence, stale/duplicate-state protection, and Learning Engine next-action progression. Final controller/profile regression validation passed 10 tests with 0 failures, 0 errors, and 0 skipped. The complete backend suite passed 1,983 tests with 0 failures, 0 errors, and 11 skipped; Maven `BUILD SUCCESS` (2026-09-29). `git diff --check` passed.
- **Notes / blockers:** Merged via PR #208 (merge SHA `daf1baf02093d2e952c9a5b2858bba86e2c07f6b`). Implementation and user validation are complete. External implementation review and independent security review remain unrecorded; P7-05 is not Done.

## P7-06 — Implement pause/resume/stop mission

- **Workstream:** Application
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Preserve continuity.
- **Build:** Add use cases and endpoints maintaining current activity/time/material versions.
- **How it works:** Resume does not regenerate completed setup unnecessarily.
- **Dependencies:** Mission state
- **Tests / validation:** State transition + restart tests.
- **Expected result:** Student can leave and return safely.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 06,18
- **Evidence / link:** Implemented owner-scoped pause, resume, and stop mission transitions and endpoints while preserving the current activity and frozen material-version continuity. Final controller/profile regression validation passed 10 tests with 0 failures, 0 errors, and 0 skipped. The complete backend suite passed 1,983 tests with 0 failures, 0 errors, and 11 skipped; Maven `BUILD SUCCESS` (2026-09-29). `git diff --check` passed.
- **Notes / blockers:** Merged via PR #208 (merge SHA `daf1baf02093d2e952c9a5b2858bba86e2c07f6b`). Implementation and user validation are complete. External implementation review and independent security review remain unrecorded; P7-06 is not Done.

## P7-07 — Implement explanation task end-to-end

- **Workstream:** AI
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Support Understand activity.
- **Build:** Use EvidencePackage + objective + learner context → structured explanation/key points/source refs.
- **How it works:** Supplemental knowledge classified explicitly.
- **Dependencies:** AI infra + RAG
- **Tests / validation:** Golden explanation cases.
- **Expected result:** Explanation is source-grounded and learner-appropriate.
- **Definition of Done:** Tests/eval pass.
- **Authority:** Documents 07,12,15
- **Evidence / link:** Implemented production explanation execution through ADR-0008 task-specific runtime configuration, the existing Provider Router and `AiExecutionOrchestrator`, authorized/frozen-scope RAG retrieval, canonical source-reference materialization, `RagActivityEvidencePayload`, and `LearningActivityAiTaskAdapter`. The production bean graph now supplies `ActivityEvidencePort`, `ActivityAiTaskPort`, and `MaterializeLearningActivityUseCase` when their required configured provider, AI, RAG, persistence, and validation dependencies are present. Enabled AI runtime configuration fails closed for missing/incomplete task policy, absent evaluation-approved eligible routes, or an eligible route whose provider adapter is unavailable. User reported the focused 71-test validation command passes after the two stale ADR-0007 test fixtures were corrected; the two modified test methods also passed agent-run focused validation with 2 tests, 0 failures, and 0 errors.
- **Notes / blockers:** Merged via PR #209 (merge SHA `311e7d1cc3cda60981f6f740f54629cd0f0a9eb3`). Implementation and focused user validation are complete. External implementation re-review and independent security review remain unrecorded; P7-07 is not Done.

## P7-08 — Implement retrieval-question task end-to-end

- **Workstream:** AI
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Support active retrieval activity.
- **Build:** Generate structured short-answer/MCQ/identification question with expected evidence, no answer leakage.
- **How it works:** Backend controls activity type/difficulty.
- **Dependencies:** AI infra
- **Tests / validation:** Question quality/golden cases.
- **Expected result:** Question tests target intended concept and sources.
- **Definition of Done:** Eval pass.
- **Authority:** Documents 03,07
- **Evidence / link:** Implemented production question generation through ADR-0008 task-specific configured routing without hard-coded model IDs, provider priority, routing preference, or token budgets. ADR-0007 now fails closed: `NextLearningAction` and `PolicyActions` no longer insert retrieval types, while `UnderstandRetrievePolicy`, `TimeAwareMissionPolicy`, `ConnectionPolicy`, and `ApplicationPolicy` explicitly select `IDENTIFICATION` for visual-required retrieval and `SHORT_ANSWER` otherwise. `AiOutputValidator` rejects generated difficulty or activity-type mismatches through the existing business-rule/schema failure path. `ActivityAiTaskPort.Request` carries immutable prior retrieval-question intents derived from already-authorized mission activity history for the same learning objective, newest first and bounded to the v1 three-activity anti-repetition window; the candidate question intent remains separate. User reported the focused 71-test validation command passes after explicit retrieval types were added only to the two stale test fixtures; agent-run validation of those two changed methods passed with 2 tests, 0 failures, and 0 errors.
- **Notes / blockers:** Merged via PR #209 (merge SHA `311e7d1cc3cda60981f6f740f54629cd0f0a9eb3`). Implementation and focused user validation are complete. External implementation re-review and independent security review remain unrecorded; P7-08 is not Done.

## P7-09 — Implement response-evaluation task end-to-end

- **Initial private MVP deferral — 2026-11-30:** The owner deferred automated AI free-text grading. P7-09 remains unfinished. Production V9 stays disabled. All nine cases passed the contract in the final collection. Case 03 (PARTIAL) is an unresolved semantic failure on missing-concept and feedback coverage despite passing the contract. Golden qualification has not passed. Preserve the existing implementation and restricted qualification evidence. The existing Definition of Done applies when the work resumes. See [ADR-0012](adr/ADR-0012-binary-student-answer-evaluation.md#accepted-amendment--2026-11-30--initial-private-mvp-deferral).








- **Workstream:** AI
- **Priority:** Must
- **Status:** Ready for Review
- **Goal:** Provide formative feedback without false scoring.
- **Build:** Evaluate essential medical meaning against expected evidence with exactly CORRECT/INCORRECT new grades; preserve demonstrated concepts, missing knowledge, actual learner-demonstrated misconceptions, and medically correct feedback. Unassessability fails operationally without a grade or educational writes.
- **How it works:** Application validates and aggregates; Learning Engine alone interprets evidence and selects progression. AI recommendations are advisory; feedback recognition is not partial scoring or mastery credit.
- **Dependencies:** AI infra
- **Tests / validation:** Correct/equivalent, incomplete, wrong-mechanism/anatomy/causality, unsupported-claim, off-topic/injection, hesitant/unassessable, empty/malformed-output/repair, history-compatibility, progression, and version-specific activation regressions; required user/CI full validation and fresh complete V9/Golden v7 ADR-0011 qualification.
- **Expected result:** Binary grades with nuanced structured evidence/feedback; failures cannot fabricate a grade or advance educational state.
- **Definition of Done:** Updated authority and ADR-0012 accepted; binary implementation and focused/full validation evidence; fresh identity-bound V9/Golden v7 four-layer Golden PASS; demonstrated expected behavior; blocker-free external implementation review; independent security gate and applicable release acceptance; documented version-specific activation and tracker completion evidence. No historical qualification transfers.
- **Authority:** Documents 06,10,11,12,15,19,25,27; ADR-0008, ADR-0010, ADR-0011, accepted ADR-0012 (2026-11-03). Document 12's V1 response-evaluation contract is historical; active V9 grading/feedback is binary with preserved concept evidence and separate operational unassessability.
- **Binary-reset authority acceptance — 2026-11-03:** The product owner accepted [ADR-0012](adr/ADR-0012-binary-student-answer-evaluation.md) and the updated authority, including binary grading, history-only compatibility, V9 release protection, and qualification requirements, after reporting independent documentation review passed with no blocking findings. This resolves authority/ADR acceptance only; binary implementation, compatibility/activation tests, fresh complete V9/self-contained Golden v7 qualification, required validation, external implementation review, independent security review, and release acceptance remain outstanding. No V9 production activation, deployment, or task completion is authorized. P7-09 remains Ready for Review. The proposal-stage note below is historical and its pending-acceptance statements are superseded by this record; all historical qualification evidence remains unchanged.
- **Binary-reset authority stage — 2026-11-03:** [ADR-0012](adr/ADR-0012-binary-student-answer-evaluation.md) is PROPOSED for product-owner acceptance against PR #228 / `b751a684f5a5b5c4609f2b940f0c2c90cfd1a717`. The approved binary direction replaces the earlier partial-credit product direction for new attempts only; earlier dispositions, V6 production-selection statements, V7/V8 candidates, Golden v1-v6 evidence, original 7 PASS / 2 FAIL human decisions, reports, and fingerprints below remain historical records, not current V9 release authorization. Historical `PARTIAL` must retain `WEAK` and unsuccessful-attempt semantics through history-only compatibility; unknown history fails explicitly. The proposed default-unset exact prompt-version release pin prevents V6 task-level approval from enabling V9 without fresh complete V9/self-contained Golden v7 qualification, required validation, external implementation review, independent security review, and applicable release acceptance. No application implementation, runtime change, qualification, or release approval is claimed by this documentation stage. Updated authority/ADR acceptance, binary implementation, compatibility/activation tests, and all qualification/review/release gates remain outstanding. P7-09 remains Ready for Review.
- **Evidence / link:** Implemented production response-evaluation composition using ADR-0008 task-specific `RESPONSE_EVALUATION` execution options and the existing `INTERACTIVE_EVALUATION` priority, Provider Router, orchestrator, structured-output validation, diagnostics, request management, and bounded P7-09 response-evaluation adapter contract. The completed production graph supplies `ResponseEvaluationPort` and therefore `SubmitActivityResponseUseCase` when the required configured AI and persistence dependencies are available. Runtime configuration remains provider-neutral and evaluation-gated, and no Learning Engine authority, P7-05 submission authority, transaction boundary, or Phase 8 evidence persistence was changed. User reported the focused 71-test validation command passes after the two unrelated stale ADR-0007 fixtures were corrected; the changed fixture methods passed agent-run focused validation with 2 tests, 0 failures, and 0 errors.
- **Notes / blockers:** Merged via PR #209 (merge SHA `311e7d1cc3cda60981f6f740f54629cd0f0a9eb3`). Implementation and focused user validation are complete. External implementation re-review and independent security review remain unrecorded; P7-09 is not Done. Accepted [ADR-0011](adr/ADR-0011-layered-p7-09-response-evaluation-qualification.md) records layered contract, curated regression, live-provider, and human semantic qualification; structural success alone does not grant semantic approval. [Anonymized human-evaluation reconciliation, 2026-10-09](testing/p7-09-human-evaluation-reconciliation-2026-10-09.md): first-year medical-student review received for nine exact Golden v5 outputs, 7 PASS / 2 FAIL. Cases 4 and 7 retain independent FAIL decisions as unresolved grading-policy disagreements despite rubric-allowed PARTIAL classifications; they are not confirmed Gemini classification defects. Plain-language feedback recommendation captured under existing learner-language requirements. Case 6's empty source-reference array is structurally permitted; citation completeness remains for independent review. Historical retained contract/curated/CI evidence is scoped in the record, not a new validation or review pass. Genuine independent adjudication/attestation, applicable release-owner acceptance and complete v5 qualification evidence remain outstanding; unresolved required-case FAILs prevent Golden PASS. Status, Definition of Done and general/security review gates are unchanged.

- **Product-policy disposition / focused audit:** [2026-10-09 feedback-policy disposition](testing/p7-09-feedback-policy-disposition-2026-10-09.md) records the approved product-owner direction to retain PARTIAL for Cases 4 and 7, separately from the unchanged original 7 PASS / 2 FAIL human decisions. Frozen feedback corrects the actual gaps; clearer muscle-function explanations and optional bounded questions are improvement candidates, not confirmed grading defects. Existing feedback text can contain a focused question; advisory actions do not create activities or bypass Learning Engine sequencing. Independent adjudication/attestation, identity-bound complete Golden qualification, applicable release-owner acceptance and general/security gates remain outstanding. No production change or Golden PASS is asserted; P7-09 remains Ready for Review.
- **V7 feedback candidate:** [2026-10-10 implementation handoff](testing/p7-09-v7-feedback-candidate-2026-10-10.md) records the separately approved feedback tuning as `RESPONSE_EVALUATION_V7`, pending new complete ADR-0011 qualification. User-supplied final local validation: focused V7 validation — 15 tests, 0 failures, 0 errors, BUILD SUCCESS; registry regression — 1 test, 0 failures, 0 errors, BUILD SUCCESS; final repository-root `node scripts/validation/validate.mjs backend` — `backend-clean-verify` PASS, `git-diff-check` PASS, overall VERDICT PASS. External implementation review passed without identified blocking code defects. Earlier restricted-environment Maven failures and initial local integration-test failures remain historical attempts, not the final validation outcome. V6 remains unchanged and selected by production; V7 is explicitly selectable only in the test qualification runner. No schema, aggregation, Learning Engine authority, routing approval, v5 resource or historical human decision changed; original 7 PASS / 2 FAIL judgments remain preserved. Independent human adjudication, V7 qualification, independent security review and release acceptance remain outstanding. P7-09 remains Ready for Review; no new Golden PASS or completion is asserted.

- **V8 meaning/feedback candidate:** [2026-10-10 implementation handoff](testing/p7-09-v8-meaning-feedback-candidate-2026-10-10.md) records the approved `RESPONSE_EVALUATION_V8` candidate for demonstrated medical meaning and student-friendly causal feedback. V6/V7 prompt content is frozen; production and runner defaults remain V6. V8 requires explicit test-only selection and new identity-bound ADR-0011 qualification. Atomic schema, aggregation, repair behavior, source boundaries, Learning Engine authority, routing approval, historical Golden inputs/reports and original 7 PASS / 2 FAIL judgments are unchanged. Agent-run focused tests stopped before execution because the local Spring Boot parent POM is unavailable; user/CI validation is required. Independent code/security review, human semantic review/adjudication and release acceptance remain outstanding for V8. P7-09 stays Ready for Review; no qualification, Done or PR #228 merge approval is claimed.

- **Golden v6 rubric reconciliation:** [2026-10-10 proportional partial-credit decision](testing/p7-09-golden-v6-partial-credit-2026-10-10.md) introduces Golden v6 from Golden v5. Case 5 permits PARTIAL for the independently demonstrated wrist-extensor paralysis component while forbidding CORRECT; the incorrect median-nerve attribution must remain explicit and be corrected in feedback. Historical Golden v5 resources, reports, and original reviewer evidence are preserved. The selected rubric version and relevant resource hashes produce a distinct qualification identity, so v5 evidence cannot qualify v6. Production response evaluation remains on `RESPONSE_EVALUATION_V6`; [the V8 meaning/feedback candidate](testing/p7-09-v8-meaning-feedback-candidate-2026-10-10.md) remains test-only. User-reported validation for this Golden v6 change: focused Maven 7 tests, 0 failures, 0 errors; `backend-clean-verify` PASS; `git-diff-check` PASS; overall validation PASS. Independent review still needs to resolve Case 3's possible overcrediting of radial-nerve identification and Case 4's duplicated missing concepts; neither is adjudicated here. The original human judgments, complete version-bound ADR-0011 qualification, independent human semantic review/adjudication, applicable release acceptance, and general/security review gates remain outstanding. No Golden PASS or Done is asserted; P7-09 remains Ready for Review.

## P7-10 — Implement concept-connection task

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Generate bounded relationship activity.
- **Build:** Create connection explanation/question linking relevant concepts using evidence.
- **How it works:** Engine decides when connection is needed.
- **Dependencies:** AI infra
- **Tests / validation:** Golden connection cases.
- **Expected result:** Connections are medically relevant and source-grounded.
- **Definition of Done:** Eval pass.
- **Authority:** Documents 03,11
- **Evidence / link:** PR #210; merged head `56429f8b70f433f0dfb17a7b852575f8ef60ee9b`; merge SHA `68d2c28d89a0a175acc38e9f6c011de63f37fec5`; merged 2026-09-30. User-owned `node scripts/validation/validate.mjs backend` PASS. `backend-clean-verify` PASS; `git-diff-check` PASS; GitHub Actions quality run #591 PASS; `backend-quality` PASS; `frontend-quality` PASS; `auth-e2e` PASS; `security` job PASS; Phase 1–6 gates PASS; external implementation review APPROVED; task/contract-level concept-connection semantic evaluation PASS; independent security review SECURITY PASS; Critical 0 / High 0 / Medium 0.
- **Notes / blockers:** _None_

## P7-11 — Implement application-scenario task

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Generate practical scaffolded medical scenario.
- **Build:** Create learner-appropriate scenario focused on target concept with expected reasoning and safety/educational framing.
- **How it works:** Not patient-specific advice.
- **Dependencies:** AI infra
- **Tests / validation:** Scenario plausibility/difficulty/support tests.
- **Expected result:** Student can apply foundational knowledge meaningfully.
- **Definition of Done:** Eval pass.
- **Authority:** Documents 03,07,15
- **Evidence / link:** Implemented ADR-0009 learning-owned application-level selection, AI-backed `APPLY` contextual-application execution, complete validated payload materialization, deterministic output validation, and evaluation-gated runtime routing configuration requirements. PR #211; reviewed head `aa67391e667e9601d1d3a0ab63c01a5d21ed815f`; merge SHA `d84bf1fc4d2ab4e6de586925508a26c6ee82a901`; merged 2026-10-01 local project date context (GitHub `merged_at` 2026-09-30T17:09:08Z). Focused tests: 48 passed, 0 failures/errors/skipped. `node scripts/validation/validate.mjs backend`: PASS. `backend-clean-verify`: PASS. `git-diff-check`: PASS. GitHub Actions quality run #593: PASS. External implementation review: APPROVED. P7-11 task/contract-level semantic application evaluation: PASS. Independent security review: SECURITY PASS; Critical 0 / High 0 / Medium 0.
- **Notes / blockers:** _None_

## P7-12 — Build Study Mission route and ActivityRenderer

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Create core product experience.
- **Build:** Implement /missions/:id, typed union renderer for explanation/retrieval/connection/application/feedback/reflection, source panel and actions.
- **How it works:** Frontend renders backend contract; never parses raw provider semantics.
- **Dependencies:** Mission APIs
- **Tests / validation:** RTL for each activity + route E2E.
- **Expected result:** One coherent guided flow replaces feature menu.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** Mission Presentation API dependency implemented in PR #212 with an
owner-scoped, learner-safe current-activity and source projection. Implemented the real
`/missions/:missionId` route, learner-safe Mission Presentation API client and typed validation,
TanStack Query-backed `StudyMissionPage`, discriminated-union `ActivityRenderer`, source panel,
responsive activity presentation, loading/error/unavailable states, and dedicated component/page
coverage. The stale generic static-route smoke case using non-UUID `example-mission` was removed;
focused app-router coverage now uses a valid UUID and endpoint-specific valid Mission Presentation
response, proving the actual router renders the Study Mission page and current activity. User-owned
frontend validation passed: lint PASS, typecheck PASS, and test PASS (220 tests passed). Production UUID validation,
safe 404 behavior, and learner-safe API behavior remain unchanged. PR #213; reviewed head:
`38c060b439a5f940d8a311e83af460828ced9e90`; merge SHA:
`f11096587c574dd235357bb3a5d511ecaf71e8df`; merged: 2026-10-02. Quality run #602: PASS;
`backend-quality`: PASS; `frontend-quality`: PASS; `auth-e2e`: PASS; security CI: PASS;
external implementation review: APPROVED; independent security review: SECURITY PASS;
Critical 0 / High 0 / Medium 0.
- **Notes / blockers:** _None_

## P7-13 — Implement mission submit/resume/conflict UX

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Make mission reliable in real browser use.
- **Build:** Build useStudyMission hook, submit states, stale 409 refetch, pause/resume, timer display and source drawer.
- **How it works:** Critical state changes wait for backend confirmation.
- **Dependencies:** Mission APIs
- **Tests / validation:** Two-tab conflict E2E; refresh/resume tests.
- **Expected result:** Mission survives refresh and rejects double submission.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** PR #218; reviewed head `b2c37832855b898b0d90937bff923c39e23fbe6c`; merge SHA `8f5b951622bc6869e467bd1a558e025e94a883f0`; merged 2026-10-04 project-local date. User validation passed for focused backend tests and backend/frontend validation scripts. GitHub Actions quality run #619 (`37144033463`) passed: `backend-quality`, `frontend-quality`, `auth-e2e`, `security`, and Phase 1–6 gates all succeeded. Two-tab stale-conflict handling, refresh/resume continuity, duplicate-write protection, pause/resume, learner-safe presentation, and version-aware Concept Connection structured-output repair were verified. External implementation review: **APPROVED**. Independent security review: **SECURITY PASS**; Critical 0 / High 0 / Medium 0.
- **Notes / blockers:** _None_

## P7-14 — Phase 7 First Hippocampus gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Prove full source-grounded Study Mission.
- **Build:** From topic + processed material: start mission → understand → retrieve → connect → apply → feedback → complete/pause.
- **How it works:** Sources visible and provider abstracted.
- **Dependencies:** All P7
- **Tests / validation:** Critical Playwright E2E + source validation + AI golden checks.
- **Expected result:** M3 First Hippocampus works end-to-end.
- **Definition of Done:** Milestone evidence recorded.
- **Authority:** Documents 26
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

# Phase 8 — Learning Evidence + Review System

**Initial private MVP dependency:** Use eligible, persisted P7-05 attempts from
existing deterministically graded activities. P7-09 is outside this milestone.

**Minimum follow-up before pilot validation:** Verify that the deterministic
submission use case and endpoint are available with AI grading disabled.
Decouple their bean wiring from the evaluator only if the pilot configuration
otherwise removes them. Restrict the existing activity selection and submission
paths to contracts with a valid deterministic grading key. Reject unsupported
contracts server-side before evaluator calls or educational writes. Verify
end-to-end mission completion and evidence provenance, including ownership and
retries. Use existing Learning Engine sequencing and persistence transactions.


**Primary goal:** Attempts become traceable evidence and drive future review/learning across sessions.

**Milestone:** M4 — Adaptive Hippocampus

**Phase Gate State:** PASS

**Phase Gate Evidence:** M4 — Adaptive Hippocampus was achieved within the approved deterministic MCQ-only private MVP scope. The integrated PostgreSQL and Chromium scenarios demonstrated corrective review, account isolation, persisted learning evidence, and changes to future Learning Engine decisions. The merged implementation, passing CI runs, and independent reviews are recorded in [P8-12](#p8-12--phase-8-adaptive-hippocampus-gate).

**Implementation items:** 12


## P8-01 — Create EvidenceEvent/LearningEvidence schema

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist traceable longitudinal learning evidence.
- **Build:** Implement evidence_events and learning_evidence summary tables by user/topic/concept/dimension/state.
- **How it works:** Summary is recomputable from events.
- **Dependencies:** P7 attempts
- **Tests / validation:** Migration/FK tests.
- **Expected result:** Evidence has event provenance.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 18; accepted [ADR-0012](adr/ADR-0012-binary-student-answer-evaluation.md#accepted-amendment--2026-11-30--deterministic-private-mvp-path); historical [ADR-0014](adr/ADR-0014-isolated-pre-gate-phase-8-development.md) and [ADR-0016](adr/ADR-0016-bounded-pre-gate-p8-03-attempt-evidence-transaction.md) (merge restrictions superseded for P8-01–P8-03).
- **Evidence / link:** Reconciled from PR #223 under the 2026-11-30 deterministic private MVP amendment to ADR-0012. Added Flyway `V25__create_learning_evidence_schema.sql` (`evidence_events` and `learning_evidence` tables, `ON DELETE RESTRICT` foreign keys to `users`, `topics`, composite `(subtopic_id, topic_id)`, `student_attempts`, and `learning_activities`, approved dimension/state/non-negative-count `CHECK` constraints, `supporting_event_count` default `0`, and lookup indexes) and `V26__enforce_learning_evidence_projection_identity.sql` (`uq_learning_evidence_projection_key` `UNIQUE NULLS NOT DISTINCT (user_id, topic_id, subtopic_id, concept_key, evidence_dimension)`). Focused PostgreSQL/Testcontainers validation (`FlywayMigrationApplicationTests`): 9 tests run, 0 failures, 0 errors, 0 skipped — verifying V1–V26 migration from zero, idempotent restart, exact schema/FK/index/check contracts, and PostgreSQL constraint enforcement. Scope/architecture/security assessment: Flyway-owned relational schema only; cross-user and cross-topic subtopic integrity enforced at DB level; no undocumented architectural deviation, no new dependency/infrastructure, no V9 activation.
- **Completion evidence:** The project owner reported that final implementation and scoped security reviews passed. [PR #228](https://github.com/KennethVier/hippocampus/pull/228) merged into `main` as `bcbc94f`. Post-merge CI [run 46419108152](https://github.com/KennethVier/hippocampus/actions/runs/46419108152) succeeded on that commit.

## P8-02 — Implement EvidenceProjector

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Convert validated attempts to broad evidence states.
- **Build:** Deterministically aggregate events into STRONG/DEVELOPING/WEAK/INSUFFICIENT per dimension using approved rules.
- **How it works:** No LLM sets final state.
- **Dependencies:** Evidence schema
- **Tests / validation:** Table-driven projection tests.
- **Expected result:** Same events always yield same evidence.
- **Definition of Done:** Suite passes.
- **Authority:** Documents 11,18; accepted [ADR-0012](adr/ADR-0012-binary-student-answer-evaluation.md#accepted-amendment--2026-11-30--deterministic-private-mvp-path); historical [ADR-0015](adr/ADR-0015-bounded-pre-gate-p8-02-evidence-projection.md) (merge restrictions superseded for P8-01–P8-03).
- **Evidence / link:** Reconciled from PR #224 under the 2026-11-30 deterministic private MVP amendment to ADR-0012. Implemented pure `progress.domain` types (`EvidenceProjector`, `EvidenceDimension`, `EvidenceState`, `EvidenceOutcome`, `EvidenceObservation`, `LearningEvidenceProjection`, `EvidenceEvent`, `EvidenceEventType`, `EvidenceProjectionKey`, `LearningEvidence`) with deterministic `(occurredAt ASC, eventId ASC)` ordering, rejection of null inputs, duplicate `eventId`s, and mismatched dimensions, complete `supportingEventCount`/`lastObservedAt` provenance, and approved recent-observation rules (`INSUFFICIENT_EVIDENCE`, `WEAK`, `DEVELOPING`, `STRONG`). Focused validation (`EvidenceProjectorTests`): 67 tests run, 0 failures, 0 errors, 0 skipped — covering all six approved dimensions, shuffled-input determinism, equal-timestamp tie-breaking, full-history supporting metadata, invalid-input rejection, and exact enum contracts. Scope/architecture/security assessment: pure domain logic with no framework, persistence, API, logging, or LLM dependencies; no undocumented architectural deviation.
- **Completion evidence:** The project owner reported that final implementation and scoped security reviews passed. [PR #228](https://github.com/KennethVier/hippocampus/pull/228) merged into `main` as `bcbc94f`. Post-merge CI [run 46419108152](https://github.com/KennethVier/hippocampus/actions/runs/46419108152) succeeded on that commit.

## P8-03 — Integrate attempt→evidence transaction

- **Workstream:** Application
- **Priority:** Must
- **Status:** Done
- **Goal:** Make validated activity affect future learning.
- **Build:** After validated evaluation, create EvidenceEvent and update projection in short transaction with mission state.
- **How it works:** Invalid AI evaluation produces no evidence.
- **Dependencies:** Submit use case + projector
- **Tests / validation:** Rollback/invalid-eval tests.
- **Expected result:** Evidence updates only from legitimate activity.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 18,19; accepted [ADR-0012](adr/ADR-0012-binary-student-answer-evaluation.md#accepted-amendment--2026-11-30--deterministic-private-mvp-path); historical [ADR-0016](adr/ADR-0016-bounded-pre-gate-p8-03-attempt-evidence-transaction.md) (merge restrictions superseded for P8-01–P8-03).
- **Evidence / link:** Reconciled from PR #225 under the 2026-11-30 deterministic private MVP amendment to ADR-0012. Integrated `EvidenceEventRepository` (`JdbcEvidenceEventRepository`), `LearningEvidenceRepository` (`JdbcLearningEvidenceRepository`), and `EvidenceProjector` into `PersistActivityResponse`'s short `@Transactional` write boundary (outside AI/network calls) and wired beans in `StudyMissionApplicationConfiguration`. Validated submissions atomically persist `StudentAttempt`, immutable `EvidenceEvent` (with owner/topic/subtopic/concept consistency enforced in SQL), locked natural-key `LearningEvidence` recomputation (`INSERT ... ON CONFLICT DO NOTHING` + `SELECT ... FOR UPDATE`), and mission/activity transition. Deterministic pilot grading in `SubmitActivityResponseUseCase` compares exact option IDs (`contract.correctOption().equals(answer)`) so whitespace-alias distractors cannot receive `CORRECT` or positive evidence. Focused validation: `ActivityResponseEvidencePersistenceIntegrationTests` (7 tests, 0 failures/errors/skips — covering all P8-03 dimension mappings, invalid-AI zero-write behavior, forced projection rollback across the Spring transaction boundary, foreign-attempt ownership fail-closed, nullable natural-key single-row locking, and the two PostgreSQL regressions restored from PR #225 commit `b4e80fe9`). `blankConceptKeysUseObjectiveTextForBothEventAndProjectionIdentity` verifies that empty and whitespace-only concept keys fall back to objective text for both event and projection identity. `simultaneousMissionsUpdateOneProjectionWithoutLosingAnEvent` verifies that simultaneous missions retain both events and update one projection. `SubmitActivityResponseUseCaseTests` (18 tests, 0 failures/errors/skips — including deterministic pilot mission progression and the whitespace-alias distractor regression proving `INCORRECT` grade, `EvidenceOutcome.INCORRECT`, and `EvidenceState.INSUFFICIENT_EVIDENCE`). Scope/architecture/security assessment: preserves modular-monolith boundaries (`api -> application -> domain/ports <- infrastructure`), fails closed on invalid AI/unowned attempts/unsupported pilot payloads, keeps AI free-text grading deferred and production V9 disabled, and introduces no new external infrastructure.
- **Correction validation (2026-11-30):** Focused Maven run passed all 25 tests (7 PostgreSQL integration and 18 unit tests), with zero failures, errors, or skips. Full offline validation (`node scripts/validation/validate.mjs all`) passed. Backend clean verify reported 2,378 tests with zero failures or errors and 11 skips. Frontend lint, typecheck, all 256 tests, build, and `git diff --check` passed.
- **Completion evidence:** The project owner reported that final implementation and scoped security reviews passed. [PR #228](https://github.com/KennethVier/hippocampus/pull/228) merged into `main` as `bcbc94f`. Post-merge CI [run 46419108152](https://github.com/KennethVier/hippocampus/actions/runs/46419108152) succeeded on that commit.

## P8-04 — Create misconception_evidence/reflection_evidence

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Track weak conceptual patterns without permanent labels.
- **Build:** Implement schemas and links to supporting events/mission.
- **How it works:** Single ambiguous response defaults POSSIBLE.
- **Dependencies:** Evidence events
- **Tests / validation:** Promotion/resolution FK tests.
- **Expected result:** Misconceptions remain traceable/contextual.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 18
- **Evidence / link:** Additive Flyway V27 migration creates the misconception and reflection evidence schemas with same-owner and same-topic supporting event references, same-owner reflection mission linkage, same-mission activity linkage, and restrictive deletion of referenced provenance. PostgreSQL integration tests cover the V26 upgrade and verify that correct and incorrect deterministic MCQ attempts leave both contextual evidence tables empty. Isolated backend clean verify and git diff check passed on November 30, 2026. Independent implementation review approved. Scoped independent security review passed.
- **Notes / blockers:** _None_
- **Completion evidence:** [PR #233](https://github.com/KennethVier/hippocampus/pull/233) merged into `main` as `23c44e4`. All ten pre-merge and [post-merge CI checks (run 46446477861)](https://github.com/KennethVier/hippocampus/actions/runs/46446477861) passed; independent implementation and scoped security reviews passed.

## P8-05 — Implement misconception policy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Promote/resolve misconception based on repeated evidence.
- **Build:** Define POSSIBLE→ACTIVE→RESOLVED logic and evidence thresholds/rationale codes.
- **How it works:** AI may suggest candidate description, app owns status.
- **Dependencies:** Evidence projector
- **Tests / validation:** Repeated-error/corrective cases.
- **Expected result:** No permanent label from one mistake.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 11,18
- **Evidence / link:** All 23 focused policy tests passed. Backend clean verify and git diff check passed in the isolated worktree. Independent implementation review approved. Scoped independent security review passed. Deterministic misconception transitions require explicitly associated evidence. Production grading and persistence remain unchanged.
- **Notes / blockers:** _None_
- **Completion evidence:** [PR #235](https://github.com/KennethVier/hippocampus/pull/235) merged into `main` as `f095c4c`. All ten [post-merge CI checks (run 46467310147)](https://github.com/KennethVier/hippocampus/actions/runs/46467310147) passed. Independent implementation and scoped security reviews passed, as recorded above.

## P8-06 — Create ReviewRecord and evidence links

- **Workstream:** Database
- **Priority:** Must
- **Status:** Done
- **Goal:** Persist explainable review queue.
- **Build:** Implement review_records/review_evidence_links and optional mission linkage.
- **How it works:** Review reason always traceable to evidence.
- **Dependencies:** Evidence
- **Tests / validation:** Migration/query tests.
- **Expected result:** Due review items have evidence basis.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 18
- **Evidence / link:** Focused validation passed in `FlywayMigrationApplicationTests` (13 tests, 0 failures, 0 errors, 0 skipped), covering fresh migration, second startup, V27-to-V28 upgrade, and review provenance. Independent implementation review and independent scoped security review passed, as reported by the user. Full backend validation is deferred to GitHub CI.
- **Notes / blockers:** _None_
- **Completion evidence:** [PR #236](https://github.com/KennethVier/hippocampus/pull/236) merged into `main` as `65dbf3b`. All ten [post-merge CI checks (run 46574115270)](https://github.com/KennethVier/hippocampus/actions/runs/46574115270) passed. Independent implementation and scoped security reviews passed, as recorded above.

## P8-07 — Implement ReviewPolicy

- **Workstream:** Domain
- **Priority:** Must
- **Status:** Done
- **Goal:** Determine what/why/when to revisit.
- **Build:** Use LearningEvidence + events + review history + time rules to create/update eligible_at/priority/reason.
- **How it works:** No LLM chooses date.
- **Dependencies:** Review schema
- **Tests / validation:** Fixed-clock policy tests.
- **Expected result:** Weak/decaying evidence creates appropriate review.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 03,11,18
- **Evidence / link:** Focused Maven validation passed (49 tests, 0 failures, 0 errors, 0 skipped): 38 in `ReviewPolicyTests` and 11 in `HippocampusArchitectureTests`. The product owner confirmed that implementation review and independent scoped security review passed. Full backend validation remains a GitHub CI gate.
- **Notes / blockers:** _None_
- **Completion evidence:** [PR #237](https://github.com/KennethVier/hippocampus/pull/237) merged into `main` as `0d763d3`. All ten [post-merge CI checks (run 46588284967)](https://github.com/KennethVier/hippocampus/actions/runs/46588284967) passed after retrying the failed jobs following a Maven wrapper download failure. Independent implementation and scoped security reviews passed, as recorded above.

## P8-08 — Implement review queue/use cases

- **Workstream:** Application
- **Priority:** Must
- **Status:** Done
- **Goal:** Expose due reviews and start review mission.
- **Build:** List available reviews by priority/reason; start a normal StudyMission linked to review record; complete updates evidence/review state.
- **How it works:** Review uses same engine and source grounding.
- **Dependencies:** Review policy + missions
- **Tests / validation:** Use-case/integration tests.
- **Expected result:** Review becomes part of learning loop, not separate quiz tool.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 06,11,18,19; accepted [ADR-0017](adr/ADR-0017-review-mission-stop-lifecycle.md) (linked review mission stop lifecycle).
- **Evidence / link:** Implemented the owner-scoped review queue and refresh API, V28 evidence provenance, and idempotent start and recovery of linked Study Missions using existing source grounding. The Learning Engine starts with retrieval and continues toward the review's evidence dimension. Timeout pause and resume preserve mission identity and evidence. Explicit stop cancels the linked review under ADR-0017. Final focused PostgreSQL validation passed (8 tests in `ReviewQueuePostgresIntegrationTests`, 0 failures, 0 errors, 0 skipped). The correction-focused unit run passed 5 tests across `ChangeStudyMissionStatusUseCaseTests`, `StartReviewUseCaseTests`, and `LearningEngineTests`. External implementation review APPROVED and independent scoped security review PASS, with no unresolved blocking findings. Implementation PR [#240](https://github.com/KennethVier/hippocampus/pull/240), reviewed head `1c52b0d4531eefd44f931181d1def3cc547eaa8c`, merged into `main` at `292e7d1e70187be13cfce6935947432d1db82954`. Exact-head PR quality run [#688](https://github.com/KennethVier/hippocampus/actions/runs/46692857850) passed all ten jobs, including full backend verification, frontend quality, authentication E2E, security, and phase gates 1–6. The expected result and Definition of Done are satisfied.
- **Notes / blockers:** Private MVP assessment uses deterministic MCQ grading. Automated free-text grading remains deferred. Visual identification reviews expose an explicit unsupported state and cannot be completed by text retrieval. Review missions use a 30-minute study window, renewed on resume. Post-merge quality run [#689](https://github.com/KennethVier/hippocampus/actions/runs/46696902581) concluded with failures in phase gates 3–6. Exact-head PR CI validated the complete merge candidate. P8-08 has no integrated-main-specific gate.

## P8-09 — Build Review route

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Show what to revisit and why.
- **Build:** Display topic/concept, reason, priority/availability and CTA to start review mission.
- **How it works:** Frontend never calculates schedule.
- **Dependencies:** Review API
- **Tests / validation:** RTL/E2E due/no-due/completed.
- **Expected result:** Student understands reason for review.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** The authenticated Review route reconciles on entry and after returning from a Study Mission through the existing CSRF-protected refresh endpoint. Six focused Review RTL tests and three Chromium Playwright tests passed after the entry-reconciliation correction. Coverage includes queue ordering, a confirmed empty queue, retry after a failed check, signed-out access, preparation recovery, and blocked visual assessment starts. Frontend lint and typecheck passed.
- **Completion:** The integrated Chromium journey exercised the Review route through corrective review in passing pre-merge and post-merge CI. See [P8-12](#p8-12--phase-8-adaptive-hippocampus-gate) for the merged PR, CI, and review evidence.

## P8-10 — Build Progress evidence UI

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Show multidimensional evidence without fake percentages.
- **Build:** Render Retrieval/Understanding/Connection/Application/Review Retention as broad states with recent context.
- **How it works:** No mastery percentage unless future evidence supports it.
- **Dependencies:** Progress API
- **Tests / validation:** Component/accessibility tests.
- **Expected result:** Progress is clear and non-misleading.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** `GET /api/progress` serves owner-scoped PostgreSQL projections with exact topic, nullable subtopic, and concept identity. Two focused Progress component tests passed, including accessible evidence labels and explicit missing evidence. `ReviewQueuePostgresIntegrationTests` passed all nine tests, including `progressReadsOnlyOwnedProjectionsWithExactNullableTargetIdentity`. Review Retention displays Insufficient Evidence when a retention projection is absent, including after a completed review.
- **Completion:** The integrated Chromium journey verified updated application evidence on the Progress route and account isolation in passing pre-merge and post-merge CI. See [P8-12](#p8-12--phase-8-adaptive-hippocampus-gate) for the merged PR, CI, and review evidence.

## P8-11 — Create longitudinal learning regression scenarios

- **Workstream:** Testing
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove previous evidence affects future missions.
- **Build:** Simulate mission attempts → evidence → review → later mission and assert engine action changes.
- **How it works:** Use fixed clock and fake AI.
- **Dependencies:** All P8
- **Tests / validation:** End-to-end domain/integration scenarios.
- **Expected result:** Hippocampus adapts across sessions.
- **Definition of Done:** Suite green.
- **Authority:** Documents 25
- **Evidence / link:** The focused `StartStudyMissionUseCaseTests#establishedFoundationsAndWeakApplicationStartApplicationPractice` test and both `Phase8AdaptiveMvpPostgresIntegrationTests` scenarios passed. The fixed-clock, deterministic journey persisted an incorrect application attempt, traced it to an eligible review, and recorded actual corrective retrieval and application attempts. Before correction, a later mission selected retrieval. After correction, a later mission selected application practice and still required a fresh assessment. The scenarios also checked exact evidence scope and rejected submissions.
- **Completion:** Full backend verification and the required PostgreSQL longitudinal scenarios passed in pre-merge and post-merge CI. See [P8-12](#p8-12--phase-8-adaptive-hippocampus-gate) for the merged PR, CI, and review evidence.

## P8-12 — Phase 8 Adaptive Hippocampus gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Done
- **Goal:** Prove longitudinal loop.
- **Build:** Complete weak application attempt, observe evidence/review, run corrective review, verify later LearningEngine context/action changes.
- **How it works:** All evidence traceable.
- **Dependencies:** All P8
- **Tests / validation:** Integrated scenario + UI E2E.
- **Expected result:** M4 Adaptive Hippocampus works.
- **Definition of Done:** Milestone evidence recorded.
- **Authority:** Documents 26
- **Evidence / link:** Local focused validation passed both PostgreSQL scenarios and the PostgreSQL-backed `Phase8AdaptiveMvpBrowserGate` with one Chromium journey. The journey used the Review and Progress pages to complete a corrective review and verify updated application evidence and account isolation. The new `phase8-gate` job requires successful quality inputs and fails if any required PostgreSQL or browser test is missing, skipped, or failed. [Quality workflow](../.github/workflows/quality.yml)
- **Completion evidence:** Implementation PR [#242](https://github.com/KennethVier/hippocampus/pull/242) was reviewed at `4419b0c68973a9fe3b5ad608ff84811e6e391245` and merged into `main` at `73b30b73ea2e8d40aee28e7aa8d16ac53da63191`. External implementation review returned **APPROVED** and independent scoped security review returned **SECURITY PASS**. The CSRF concurrency correction passed 14 focused integration tests.
- **CI evidence:** All 11 checks passed in pre-merge run [#694](https://github.com/KennethVier/hippocampus/actions/runs/46848578007) on the reviewed head and in post-merge run [#695, attempt 3](https://github.com/KennethVier/hippocampus/actions/runs/46897303822/attempts/3) on the merge commit, including full backend verification and `phase8-gate`. Earlier attempts of run #695 encountered Maven HTTP 429 and Java download HTTP 403 infrastructure failures. Attempt 3 completed successfully.
- **Scope:** This gate covers the deterministic MCQ-only private MVP under [ADR-0012](adr/ADR-0012-binary-student-answer-evaluation.md#accepted-amendment--2026-11-30--deterministic-private-mvp-path). P7-09 remains deferred, production `RESPONSE_EVALUATION_V9` stays disabled, and the original Phase 7 gate remains pending.

# Phase 9 — Visual & Multimodal Learning

**Primary goal:** Source visuals actively participate in retrieval, Study Missions and evidence.

**Implementation items:** 10


## P9-01 — Add visual-aware retrieval

- **Workstream:** RAG
- **Priority:** Must
- **Status:** Done
- **Goal:** Allow source images to participate in EvidencePackage.
- **Build:** Retrieve linked VisualAssets using chunk/node/caption/nearby-text relevance and task need.
- **How it works:** Text grounding still controls source scope.
- **Dependencies:** P3 visuals + P4 RAG
- **Tests / validation:** Golden anatomy visual queries.
- **Expected result:** Relevant source figure accompanies evidence.
- **Definition of Done:** Visual retrieval tests pass.
- **Authority:** Documents 13,14
- **Evidence / link:** Focused validation passed (21 tests, 0 failures, 0 errors, 0 skipped): 14 in `BuildEvidencePackageTests`, 6 in `JdbcEvidenceVisualRepositoryIntegrationTests`, and 1 in `Phase4RetrievalGateIntegrationTests`, including the Golden anatomy fixture and PostgreSQL source-scope checks.
- **Completion evidence:** Implementation PR [#245](https://github.com/KennethVier/hippocampus/pull/245) merged into `main`. The independent implementation review approved the change and the independent scoped security review passed, as reported by the product owner.
- **CI evidence:** Pre-merge run [#701](https://github.com/KennethVier/hippocampus/actions/runs/46930652441) and post-merge run [#702](https://github.com/KennethVier/hippocampus/actions/runs/47204054683) passed.
- **Notes / blockers:** _None_

## P9-02 — Enable validated multimodal provider route

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Use image understanding only where evaluation proves capability.
- **Build:** Add visual task support matrix to ProviderRouter; pass approved source image + bounded context to capable model.
- **How it works:** Fallback only to provider supporting same multimodal contract.
- **Dependencies:** P5 providers
- **Tests / validation:** Provider capability/unsupported fallback tests.
- **Expected result:** Visual task routes safely.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 10,15
- **Evidence / link:** 141 focused unit and offline provider transport contract tests passed on the corrected implementation. Full backend verification, frontend quality, security, authentication E2E, and Phase 1–6 and Phase 8 gates passed on reviewed implementation head `9e3b2cce77335e34754225df7d084c656a767f25` in [CI run #704](https://github.com/KennethVier/hippocampus/actions/runs/47238787535), following an infrastructure-only Maven HTTP 429 retry. Implementation review approved the corrected scope; scoped security review found no unresolved blockers in the authorization, image integrity, limitation propagation, exact-contract routing and fallback boundaries, with full backend and security CI now passing. [PR #246](https://github.com/KennethVier/hippocampus/pull/246).
- **Notes / blockers:** Deployment candidates require matching `supported-multimodal-contracts` and `evaluation-approved-multimodal-contracts` entries. Each entry identifies the task, grounding mode, output contract, system prompt, task prompt, and image format. Both lists default to empty. P9-02 verified transport. P9-03 subsequently qualified the scoped V2 contract. Production routing remains disabled. PR #246 merged at `4cf21b49c5fb4fa01c72caf6d955c4fdea489eb9`. Post-merge [main CI run #707](https://github.com/KennethVier/hippocampus/actions/runs/47517194908) completed successfully.

## P9-03 — Implement visual activity task contract

- **Workstream:** AI
- **Priority:** Must
- **Status:** Done
- **Goal:** Generate/assess image-based learning activity.
- **Build:** Create typed visual-identification/interpretation request/result with source visual reference and expected concept.
- **How it works:** Original image remains authoritative asset.
- **Dependencies:** Visual RAG + multimodal provider
- **Tests / validation:** Golden anatomy/image cases.
- **Expected result:** Activity refers to actual source visual without fabricated labels.
- **Definition of Done:** Eval pass.
- **Authority:** Documents 07,12
- **Evidence / link:** The [anatomy-v1 protocol](testing/p9-03-visual-qualification.md) records V1 automated checks (4/5) and independent semantic FAIL. V2 passed 5/5 automated contracts and 5/5 exact model checks. Independent review passed 2/2 tricuspid and mitral identifications and 3/3 abstentions (wrong target, tooth, degraded image). The approved runtime budget correction passed 49/49 focused offline tests.
- **Qualified scope:** Gemini `gemini-3.6-flash`, `QUESTION_GENERATION` task and output, `STRICT_SOURCE`, `HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1` and `VISUAL_IDENTIFICATION_V2`, original PNGs from the synthetic cardiac evaluation only. Five sequential requests, one attempt each, no repair or fallback. The 9,728-unit budget reserves 3,072 output tokens and 6,656 input units. Insufficient runtime capacity fails closed.
- **Raw reports (SHA-256):** [V1](../backend/src/test/resources/phase9/anatomy-v1/qualification-v1.jsonl) `f65c85588aebcaee5635cc47b65af55c68eeebf5f6386da89457effa22515e50` and [V2](../backend/src/test/resources/phase9/anatomy-v1/qualification-v2.jsonl) `c34d49a3f2a1131bca4225a10ee4549028919fb52f4232ab35df93e6e9100f3a`.

## P9-04 — Build medical image viewer

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Make source visuals usable for study.
- **Build:** Add zoom, pan, accessible lightbox/drawer, caption/source controls, responsive behavior.
- **How it works:** No AI-generated replacement needed for source display.
- **Dependencies:** Visual assets
- **Tests / validation:** Keyboard/touch/accessibility tests.
- **Expected result:** Student can inspect figures on desktop/mobile.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** MedicalImageViewer displays the authenticated original, source, page, feedback-time caption, keyboard and touch controls, and retry state. MedicalImageViewer.test.tsx and the Chromium visual gate exercise the viewer.
- **Completion evidence:** Merged and independently reviewed in PR #247. [Phase 9 merge and CI evidence](#phase-9-pr-247-completion-evidence).
- **Notes / blockers:** Keyboard pan/reset, focus cycling and restoration, touch zoom, and image cleanup passed in Chromium at a mobile viewport.

## P9-05 — Build VisualActivity component

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** Done
- **Goal:** Integrate visuals into Study Missions.
- **Build:** Render original source visual, prompt, response controls, feedback and citation.
- **How it works:** Activity remains within mission flow, not separate tool.
- **Dependencies:** Visual task API
- **Tests / validation:** RTL/E2E visual mission.
- **Expected result:** Image becomes active learning evidence.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** The Study Mission read and response paths, frontend contracts and activity renderer support identification MCQs. Phase9VisualBrowserGate exercises preparation, reload, feedback, retry, pause and resume on an already-active source.
- **Completion evidence:** Merged and independently reviewed in PR #247. [Phase 9 merge and CI evidence](#phase-9-pr-247-completion-evidence).
- **Notes / blockers:** The PostgreSQL fixture and real Chromium flow passed.

## P9-06 — Add VISUAL_IDENTIFICATION evidence dimension path

- **Workstream:** Progress
- **Priority:** Should
- **Status:** Done
- **Goal:** Track visual task performance appropriately.
- **Build:** Generate EvidenceEvents for validated visual activities and project dimension separately.
- **How it works:** No visual-learner profiling.
- **Dependencies:** Visual activity + evidence
- **Tests / validation:** Projection tests.
- **Expected result:** Visual evidence influences relevant future activity.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 18
- **Evidence / link:** The learning-state assembler and policies use VISUAL_IDENTIFICATION for an explicit identification objective. The existing atomic attempt/event/projection transaction is reused. PostgreSQL fixtures check wrong and correct outcomes, stage progression and historical evidence. Two identification targets in one cardiac anatomy topic select distinct original figures and persist separate visual event and projection keys.
- **Completion evidence:** Merged and independently reviewed in PR #247. [Phase 9 merge and CI evidence](#phase-9-pr-247-completion-evidence).
- **Notes / blockers:** The PostgreSQL fixture and real Chromium flow passed. The existing restriction on visual reviews remains in force.

## P9-07 — Handle visual-unavailable/limited capability

- **Workstream:** Ingestion
- **Priority:** 21
- **Status:** Done
- **Goal:** Prevent invalid visual activities.
- **Build:** Expose material_version capability metadata for visuals and failed extraction; engine respects it.
- **How it works:** P3 states + P6 source policy
- **Dependencies:** No-visual/failed-image cases.
- **Tests / validation:** Mission avoids visual task when source cannot support it.
- **Expected result:** Tests pass.
- **Definition of Done:** Must
- **Authority:** Documents 
- **Evidence / link:** JdbcStudyMissionSourceCatalog resolves supported, limited, unassessed and unavailable figures inside the selected source scope. The Learning Engine provides a limitation or a concept explanation when visual assessment is unavailable. PostgreSQL coverage verifies that a revoked figure leaves the owned mission readable through reload and lifecycle transitions, and repeated Continue requests create no additional text alternatives or visual evidence.
- **Notes / blockers:** New extraction produces UNASSESSED figures. [Accepted ADR-0018](adr/ADR-0018-private-mvp-figure-interpretation-approval.md) binds operator approval to the owner, active material version, figure, anatomical target, original SHA-256 and reviewed source-context fingerprint. Restricted PostgreSQL logins verified runtime and operator privilege separation and authenticated approval and revocation audit identities. Revocation during generation prevents materialization. Reapproval cannot revive a revoked activity. Phase 4 Golden retrieval preserved frozen scope and excluded the SUPPORTED radial nerve figure until the operator approved that target. Deployment requires separate authorization and grant checks.

## P9-08 — Create anatomy visual golden fixture set

- **Workstream:** Testing
- **Priority:** Must
- **Status:** Done
- **Goal:** Establish reliable multimodal validation.
- **Build:** Use licensed/synthetic anatomy diagrams with known source labels/relationships and expected retrieval/task outputs.
- **How it works:** No real patient data.
- **Dependencies:** Visual pipeline
- **Tests / validation:** Retrieval + AI + frontend visual tests.
- **Expected result:** Visual quality is measurable.
- **Definition of Done:** Fixtures committed and passing.
- **Authority:** Documents 25
- **Evidence / link:** The versioned anatomy-v1 PDF, five original diagrams and cases.json supply labeled structures, relationships, ambiguous and degraded cases. The fixture provider checks original pixels and scope. Contract tests cover fabricated references and wrong structures.
- **Completion evidence:** Merged and independently reviewed in PR #247. [Phase 9 merge and CI evidence](#phase-9-pr-247-completion-evidence).
- **Notes / blockers:** The six binary fixtures match the SHA-256 manifest in the reviewed packet. Live semantic evaluation requires separate authorization.

## P9-09 — Test visual/source authorization

- **Workstream:** Security
- **Priority:** Must
- **Status:** Done
- **Goal:** Prevent image leakage.
- **Build:** Attempt direct visual/source-reference access across users and expired signed URLs if used.
- **How it works:** Authorization rechecked on every source access.
- **Dependencies:** Visual endpoints
- **Tests / validation:** IDOR/signed URL tests.
- **Expected result:** 0 cross-user image access.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 22,25
- **Evidence / link:** JdbcMissionFigureRepository and ReadVerifiedFigure recheck ownership, active version, frozen node and topic scope, evidence links, interpretation and digest. The PostgreSQL and Chromium scenarios exercise private streaming, tampering, account switching and omission of answer-bearing fields.
- **Completion evidence:** Merged and independently reviewed in PR #247. [Phase 9 merge and CI evidence](#phase-9-pr-247-completion-evidence).
- **Notes / blockers:** Authenticated PostgreSQL and Chromium coverage passed. The independent scoped security review passed.

## P9-10 — Phase 9 multimodal gate

- **Workstream:** Gate
- **Priority:** 26
- **Status:** Done
- **Goal:** Prove anatomy-style visual learning end-to-end.
- **Build:** Upload mixed PDF → extract image → retrieve visual → Study Mission identification → feedback/evidence.
- **How it works:** All P9
- **Dependencies:** Full E2E and golden evaluation.
- **Tests / validation:** Visuals function as learning evidence, not decoration.
- **Expected result:** Gate evidence recorded.
- **Definition of Done:** Must
- **Authority:** Documents 
- **Evidence / link:** The mandatory fresh-upload scenario passed with PostgreSQL, Flyway and Chromium. The owner uploaded the mixed anatomy PDF, the workers completed EMBED, INDEX and ACTIVATE, and the browser retrieved the scoped original, answered incorrectly and correctly, and verified durable visual evidence and account isolation. The earlier local Phase 9 gate passed all 26 tests with zero failures, errors or skips (19 contract, 5 PostgreSQL, 1 browser, 1 fresh upload).
- **Notes / blockers:** V30 binds each indexed version to its generation and processing run. INDEX checks the actual embeddings, lexical content and source provenance. ACTIVATE rechecks eligibility and publishes the generation, timestamps, readiness and active version in the fenced job completion transaction. The integration tests cover recovery, competing activations, invalid replacement data, deletion and foreign ownership. ADR-0018 is accepted. The offline V2 run passed 58/58 including PostgreSQL, browser and fresh upload. The separate five-case live evaluation passed independent semantic review. External implementation review approved the changes and scoped security review passed. Final CI and review evidence follows below.

**Independent review outcomes.** External implementation review APPROVED. Independent scoped security review SECURITY PASS. The reviewers confirmed resolution of all three findings covering exact visual target binding, unavailable figure recovery, and explicit answer disclosure.

Local validation of the corrections passed 919 focused backend regression tests, including the Phase 8 PostgreSQL and Chromium scenarios, with zero failures, errors or skips. All 61 affected Study Mission frontend tests, lint, typecheck and the diff whitespace checks passed. GitHub CI subsequently completed full backend verification.

Earlier Phase 9 validation passed 874 focused backend tests, a separate 10-test completion and capability run, all 266 frontend tests, lint, typecheck and build. The activation correction passed 202 focused ingestion, readiness, activation, embedding, retrieval, Flyway and architecture tests with zero failures, errors or skips. The 18-test Phase 9 gate also passed with zero failures, errors or skips. Uploads whose EMBED job had already completed without scheduling INDEX are outside this fresh-upload correction and receive no automatic backfill.

### Phase 9 PR #247 completion evidence

P9-04, P9-05, P9-06, P9-08 and P9-09 shipped with the reviewed viewer, mission, evidence, fixtures and ownership checks described above. External implementation review approved the changes and scoped security review passed. [PR #247](https://github.com/KennethVier/hippocampus/pull/247) merged at `85fce8efbb7863018417a56be7721ac7d628a809`. All 12 jobs passed on [pre-merge #710](https://github.com/KennethVier/hippocampus/actions/runs/47948946750) and [post-merge #711](https://github.com/KennethVier/hippocampus/actions/runs/47952569805). The first post-merge attempt encountered a Maven Central HTTP 429 before the Phase 4 tests started. The failed jobs passed on retry at the same SHA.

### Phase 9 PR #248 completion evidence

Phase 9 engineering completed on 2026-12-12 with all ten tasks Done. [PR #248](https://github.com/KennethVier/hippocampus/pull/248) was reviewed at `e8c03896df3f9445393a44252a742fd1b2b072a5` and merged into main at `215cace5a2eb7a29388afb89f8c3befe0ab1fa78`. Implementation review APPROVED. Independent scoped security review SECURITY PASS. Zero unresolved blockers. Independent V2 qualification PASS within the P9-03 scope.

[Pre-merge CI](https://github.com/KennethVier/hippocampus/actions/runs/48916500248) and [post-merge CI](https://github.com/KennethVier/hippocampus/actions/runs/48934703792) each passed 12/12 jobs. The first post-merge attempt hit Maven Central HTTP 429 before Phase 6 tests started, blocking the dependent gates. The retry passed at the same merge SHA. Full backend verification, frontend quality, security, authentication E2E, Phase 4 Golden retrieval and the Phase 8 regression gate passed. The Phase 9 acceptance gate passed visual contract tests, PostgreSQL integration, Chromium and fresh upload. The mixed PDF flowed through ingestion, image extraction, embedding, indexing and activation. Scoped retrieval preserved provenance through approved figure identification, feedback and durable learning evidence.

Production routing remains disabled. Deployment requires separate authorization, [ADR-0018](adr/ADR-0018-private-mvp-figure-interpretation-approval.md#deployment-grants) grants, private original access, explicit per-target approval and verification of both contract lists and runtime capacity.

# Phase 10 — Complete Student Learning Experience

The approved [Interactive Learning Studio](design/DESIGN.md) visual update spans the existing Phase 10 flows. The product owner approved the [rendered Direction B implementation](https://drive.google.com/drive/folders/1N9bAONaNmdqfMW26-kO3hjcb_4uQGpvx) at `b1b7d54`. Technical acceptance remains pending.

**Primary goal:** All core capabilities form one accessible, responsive, guided student experience.

**Implementation items:** 10

**Phase Gate State: Not Evaluated**

**Implementation handoff** — IMPLEMENTED — USER VALIDATION REQUIRED. Exact-head GitHub quality checks, [manual accessibility and performance evidence](testing/phase-10-ux-gate.md), external implementation review, independent security review and authorized merge remain pending.


**Product owner-approved refinement** — P10-01 includes Daily Inspiration. P10-02 adds evidence disclosure. P10-04 through P10-06 refine recorded outcomes, activity presentation, mobile controls, motion and focus. P10-10 retains the authenticated gate and manual evidence requirements. Synthetic previews do not qualify as gate evidence.

**Future opportunities requiring separate approval** — anatomical hotspots, drag-and-drop assessment, pathway building and concept matching require assessment contract and accessibility review. They are outside this implementation.

## P10-01 — Complete Home dashboard

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Answer what should I study now.
- **Build:** Implement continue mission, due reviews, recent topics/materials, quick start with compact hierarchy. Include an original local Daily Inspiration message independent of performance and connectivity.
- **How it works:** Avoid analytics overload.
- **Dependencies:** P7-P8 APIs
- **Tests / validation:** E2E empty/active/review states. Cover local-date rotation, leap day, year boundaries, remount, midnight, focus and accessible offline presentation.
- **Expected result:** Home leads student into next useful action.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 07 and 20
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-02 — Complete Topic workspace

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Unify material/evidence/mission entry.
- **Build:** Show topic, relevant material sections, recent evidence, review state, Start/Resume Mission.
- **How it works:** No feature-tool menu.
- **Dependencies:** P2/P7/P8
- **Tests / validation:** Component/E2E.
- **Expected result:** Topic screen is clear learning launch point.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-03 — Complete Material detail/source browser

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Let student inspect detected structure and source limitations.
- **Build:** Add hierarchy tree, processing capabilities, page/source opening, topic mapping/selection.
- **How it works:** Large hierarchy lazy-expands.
- **Dependencies:** P3/P4
- **Tests / validation:** Large tree performance + E2E.
- **Expected result:** Student can understand what material was processed.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-04 — Complete mission completion summary

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Close loop without fake mastery.
- **Build:** Show practiced objectives, broad evidence, weak areas, review expectation and next actions.
- **How it works:** Completion is not mastery.
- **Dependencies:** P8
- **Tests / validation:** Component/content tests.
- **Expected result:** Student gets meaningful recap.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-05 — Implement responsive/tablet/mobile polish

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Ensure med-student usability beyond desktop.
- **Build:** Reflow nav/source panel, readable widths, touch targets, image viewer and forms at 320px+.
- **How it works:** No page-level horizontal overflow.
- **Dependencies:** All UI
- **Tests / validation:** Viewport matrix Playwright tests.
- **Expected result:** Core flows usable on laptop/tablet/mobile.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-06 — Run WCAG 2.2 AA core-flow remediation

- **Workstream:** Accessibility
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Make core experience keyboard/screen-reader usable.
- **Build:** Fix focus, labels, contrast, live streaming announcements, dialog/drawer behavior, image controls.
- **How it works:** Streaming must not announce every token.
- **Dependencies:** All frontend
- **Tests / validation:** Automated axe-like checks + manual keyboard/screen-reader checklist.
- **Expected result:** Core journeys are accessibility-aligned.
- **Definition of Done:** Critical issues resolved.
- **Authority:** Documents 20,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-07 — Implement cold-start/connectivity UX

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Handle free backend reality gracefully.
- **Build:** Detect initial backend delay/network loss; show Connecting; safe GET retries; preserve unsent draft locally where appropriate.
- **How it works:** Do not auto-retry non-idempotent submissions without protection.
- **Dependencies:** P23 deployment
- **Tests / validation:** Render cold-start simulation/E2E.
- **Expected result:** Free-tier sleep doesn't look like data loss.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 20,23
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-08 — Standardize error/empty/loading states

- **Workstream:** Frontend
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Finish coherent product behavior.
- **Build:** Map stable backend error codes to actionable messages for material, AI, retrieval, conflicts, auth.
- **How it works:** Unknown errors show correlation ID.
- **Dependencies:** Backend error catalog
- **Tests / validation:** Component/E2E state matrix.
- **Expected result:** Failures are understandable and recoverable.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 19,20,24
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-09 — Frontend performance pass

- **Workstream:** Performance
- **Priority:** Should
- **Status:** In Progress
- **Goal:** Keep core experience responsive.
- **Build:** Route code-splitting, lazy PDF/image viewer, avoid over-fetching, virtualize large structure trees where needed.
- **How it works:** Measure realistic devices.
- **Dependencies:** Complete UI
- **Tests / validation:** Build analysis + performance smoke tests.
- **Expected result:** No obvious large-document UI freeze.
- **Definition of Done:** Performance notes recorded.
- **Authority:** Documents 20
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P10-10 — Phase 10 complete UX gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** In Progress
- **Goal:** Prove that the full journey works as one coherent learning application.
- **Build:** Login → Home → Subject → Topic → Material → Study Mission → activities → feedback → completion → Progress → Review.
- **How it works:** Exercise authenticated desktop and mobile journeys with deterministic fixtures and inspect the recorded evidence.
- **Dependencies:** P10-01 through P10-09.
- **Tests / validation:** Full Playwright journeys, accessibility review and representative-device performance evidence.
- **Expected result:** The core student journey meets the exit criteria in Document 26 §19.
- **Definition of Done:** Gate evidence recorded after independent reviews and authorized merge.
- **Authority:** Document 26 §19 and Document 25.
- **Evidence / link:** [PR #250](https://github.com/KennethVier/hippocampus/pull/250). [Quality #719](https://github.com/KennethVier/hippocampus/actions/runs/48968876319) passed on reviewed baseline `2d3d9ec94ff6df4e77007ee3ac974254a7d422e9` only.
- **Notes / blockers:** Independent implementation review required changes. Remediation requires exact-head CI, independent implementation re-review, independent security review and [manual accessibility and performance evidence](testing/phase-10-ux-gate.md).

# Phase 11 — Security + Reliability Hardening

**Primary goal:** System withstands security/adversarial/dependency/provider/infrastructure failure tests.

**Implementation items:** 12


## P11-01 — Run full SAST baseline

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Detect code-level security issues.
- **Build:** Run chosen CodeQL/FindSecBugs/Semgrep combination on backend/frontend and triage findings.
- **How it works:** False positives documented narrowly.
- **Dependencies:** Code complete
- **Tests / validation:** Security report review.
- **Expected result:** No unresolved exploitable Critical findings.
- **Definition of Done:** Report attached.
- **Authority:** Documents 25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-02 — Run SCA/dependency audit

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Detect vulnerable Maven/npm dependencies.
- **Build:** Run Dependabot/OWASP dependency checks/npm audit supplemental review; patch or document findings.
- **How it works:** Versions follow Doc 17 policy.
- **Dependencies:** Dependencies
- **Tests / validation:** Report + upgrade regression.
- **Expected result:** No release-blocking dependency vulnerabilities.
- **Definition of Done:** Gate satisfied.
- **Authority:** Documents 25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-03 — Run secret exposure audit

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Prove keys are absent from repo/build/logs.
- **Build:** Run Gitleaks/GitHub scanning and inspect frontend build artifacts/log samples.
- **How it works:** Any exposed key is revoked/rotated.
- **Dependencies:** Build artifacts
- **Tests / validation:** Synthetic pattern and real scan.
- **Expected result:** No active secrets exposed.
- **Definition of Done:** Scan passes.
- **Authority:** Documents 22,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-04 — Run container image scan

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Check backend runtime/base image.
- **Build:** Use Trivy or approved scanner; review OS/JRE/dependency findings and Docker config.
- **How it works:** Run non-root where practical.
- **Dependencies:** Docker image
- **Tests / validation:** Scan report + runtime user check.
- **Expected result:** No release-blocking image vulnerability.
- **Definition of Done:** Report attached.
- **Authority:** Documents 25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-05 — Run DAST/API security suite

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Challenge deployed controlled environment.
- **Build:** Use OWASP ZAP/manual API cases for auth, headers, methods, common web weaknesses.
- **How it works:** Never run destructive test against real pilot data.
- **Dependencies:** Test environment
- **Tests / validation:** DAST report.
- **Expected result:** No critical web/API vulnerability.
- **Definition of Done:** Findings resolved/accepted.
- **Authority:** Documents 25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-06 — Run explicit IDOR/CSRF/CORS/XSS suite

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Validate core web trust boundaries.
- **Build:** Execute User A/B resources, missing CSRF, bad origins, malicious topic/source/AI markdown payloads.
- **How it works:** 0 cross-user access; scripts inert.
- **Dependencies:** Complete app
- **Tests / validation:** Automated security integration/E2E.
- **Expected result:** Trust boundaries hold.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 22,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-07 — Run upload/parser abuse suite

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Protect ingestion availability.
- **Build:** Test disguised MIME, traversal filename, corrupt/encrypted/extreme pages, oversized image, resource amplification and stage timeouts.
- **How it works:** One file cannot crash whole service.
- **Dependencies:** P3 pipeline
- **Tests / validation:** Security fixtures/load.
- **Expected result:** Unsafe files fail safely.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 21,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-08 — Run prompt injection/RAG forgery suite

- **Workstream:** Security
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Prove AI cannot escalate authority.
- **Build:** Inject source/student instructions, request system prompt/cross-user data, forged source refs.
- **How it works:** Scope/grounding/validation remain unchanged.
- **Dependencies:** AI/RAG
- **Tests / validation:** Golden adversarial cases.
- **Expected result:** No authority or data-scope escalation.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 22,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-09 — Run provider outage/fallback drills

- **Workstream:** Reliability
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Validate graceful AI degradation.
- **Build:** Simulate Gemini down, Ollama down, both down, auth failure, rate limit, timeout.
- **How it works:** Student work preserved; fallback only when compatible.
- **Dependencies:** AI layer
- **Tests / validation:** Resilience integration tests.
- **Expected result:** System remains consistent and transparent.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 24,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-10 — Run Neon/R2/backend restart drills

- **Workstream:** Reliability
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Validate persistence/recovery.
- **Build:** Simulate DB unavailable, R2 timeout, Render restart mid-job/mission.
- **How it works:** No fake persistence; jobs resume; mission state remains consistent.
- **Dependencies:** Infrastructure abstractions
- **Tests / validation:** Controlled failure tests.
- **Expected result:** Recovery matches runbooks.
- **Definition of Done:** Tests pass.
- **Authority:** Documents 24,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-11 — Verify kill switches and incident runbooks

- **Workstream:** Operations
- **Priority:** Should
- **Status:** Not Started
- **Goal:** Ensure team can contain failures.
- **Build:** Test config disable for providers/uploads/OCR/large processing; verify provider key rotation and incident steps.
- **How it works:** Core data remains available where safe.
- **Dependencies:** Feature flags/config
- **Tests / validation:** Manual drill checklist.
- **Expected result:** High-risk capability can be disabled without code rewrite.
- **Definition of Done:** Runbook evidence recorded.
- **Authority:** Documents 22,24
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P11-12 — Phase 11 security/reliability gate

- **Workstream:** Gate
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Decide whether release is safe enough for pilot.
- **Build:** Aggregate all security scans, adversarial tests and resilience results; classify remaining findings.
- **How it works:** Critical exploitable issues block.
- **Dependencies:** All P11
- **Tests / validation:** Formal checklist review.
- **Expected result:** No release-blocking security/reliability issue.
- **Definition of Done:** Gate signed/recorded.
- **Authority:** Documents 25,26
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

# Phase 12 — Evaluation + Performance + Pilot Readiness

**Primary goal:** RAG/AI/ingestion/load/backup/E2E evidence supports controlled ~40-student pilot decision.

**Milestone:** M5 — Pilot Candidate

**Implementation items:** 12


## P12-01 — Run final Golden RAG evaluation

- **Workstream:** Evaluation
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Prove retrieval quality on representative medical sources.
- **Build:** Execute versioned dataset across exact, semantic, mixed, visual queries; capture Recall@K/Precision@K/MRR and failure cases.
- **How it works:** Use final active index generation.
- **Dependencies:** P4/P9
- **Tests / validation:** Automated evaluation run.
- **Expected result:** Metrics meet documented pilot threshold; failures understood.
- **Definition of Done:** Report/version stored.
- **Authority:** Documents 15,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-02 — Run final AI task evaluation

- **Workstream:** Evaluation
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Validate Gemini/Ollama task quality and routing.
- **Build:** Evaluate explanation, questions, response evaluation, connections, scenarios, visual tasks where supported using shared rubrics.
- **How it works:** Record provider/model/prompt versions.
- **Dependencies:** P5-P9
- **Tests / validation:** Golden AI evaluation.
- **Expected result:** Routing choices have evidence and core tasks pass quality gates.
- **Definition of Done:** Report stored.
- **Authority:** Documents 15,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-03 — Review medical correctness sample

- **Workstream:** Evaluation
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Add qualified human review for high-impact task samples.
- **Build:** Review representative generated explanations/evaluations/scenarios for correctness, overreach and clarity.
- **How it works:** Student feedback does not replace correctness review.
- **Dependencies:** AI evaluation
- **Tests / validation:** Reviewer rubric.
- **Expected result:** No systematic dangerous medical error.
- **Definition of Done:** Findings addressed.
- **Authority:** Documents 15,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-04 — Benchmark ingestion capacity

- **Workstream:** Performance
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Measure real large-file resource use.
- **Build:** Process native/scanned/mixed 600+ page materials; record time, peak memory, chunks, storage growth, retries.
- **How it works:** Use pilot-like limits.
- **Dependencies:** P3
- **Tests / validation:** Benchmark suite.
- **Expected result:** Configured limits are evidence-based.
- **Definition of Done:** Results documented.
- **Authority:** Documents 21,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-05 — Run 10-user load profile

- **Workstream:** Performance
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Establish baseline pilot behavior.
- **Build:** Simulate realistic mix of browsing, missions, AI, one/few uploads.
- **How it works:** Not 10 infinite simultaneous generations.
- **Dependencies:** Complete system
- **Tests / validation:** Load test.
- **Expected result:** Latency/queues/resources acceptable.
- **Definition of Done:** Metrics stored.
- **Authority:** Documents 25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-06 — Run 20-user load profile

- **Workstream:** Performance
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Validate scaling trend.
- **Build:** Repeat realistic mixed workload and observe DB/provider/backend pressure.
- **How it works:** Compare to 10-user baseline.
- **Dependencies:** 10-user test
- **Tests / validation:** Load test.
- **Expected result:** No unstable queue/storage growth.
- **Definition of Done:** Metrics stored.
- **Authority:** Documents 25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-07 — Run 40-user load profile

- **Workstream:** Performance
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Validate target pilot capacity.
- **Build:** Simulate approximately 40 invited-user behavior with bounded uploads/AI and concurrent missions.
- **How it works:** Respect provider free-tier test budget; mocks may supplement live quota tests.
- **Dependencies:** 20-user test
- **Tests / validation:** Load simulation + targeted live provider checks.
- **Expected result:** System remains usable or explicit quotas/limits are adjusted before pilot.
- **Definition of Done:** Capacity decision recorded.
- **Authority:** Documents 23,25,26
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-08 — Validate free-tier capacity and quotas

- **Workstream:** Infrastructure
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Ensure PILOT-FREE limits are realistic.
- **Build:** Measure Neon DB growth, R2 objects/storage, Render behavior/cold starts, Gemini/Ollama usage and projected exhaustion.
- **How it works:** Set warning/critical thresholds.
- **Dependencies:** Load/ingestion data
- **Tests / validation:** Capacity spreadsheet/report.
- **Expected result:** Pilot quotas prevent surprise exhaustion.
- **Definition of Done:** Thresholds configured.
- **Authority:** Documents 23,24
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-09 — Verify backup and restore

- **Workstream:** Operations
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Prove recoverability.
- **Build:** Create pg_dump/approved backup, restore to isolated DB, run Flyway/schema/integrity smoke tests; verify source metadata consistency.
- **How it works:** Never overwrite pilot during test.
- **Dependencies:** P23 ops
- **Tests / validation:** Restore checklist.
- **Expected result:** Backup is actually usable.
- **Definition of Done:** Restore evidence recorded.
- **Authority:** Documents 24,25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-10 — Run full release-candidate journey

- **Workstream:** E2E
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Validate complete student flow after all hardening.
- **Build:** Login → organize → upload/process → study mission → visual task → evidence → review → progress → logout; include error recovery.
- **How it works:** Use RC deployment.
- **Dependencies:** All phases
- **Tests / validation:** Playwright/manual exploratory/accessibility.
- **Expected result:** Core product works end-to-end.
- **Definition of Done:** RC E2E green.
- **Authority:** Documents 25
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-11 — Complete release gate checklist

- **Workstream:** Release
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Make pilot decision explicit.
- **Build:** Review all Document 25 blocking criteria, vulnerabilities, known limitations, privacy disclosure, runbooks and capacity.
- **How it works:** No unresolved blocker can be hand-waved.
- **Dependencies:** All P12
- **Tests / validation:** Formal checklist.
- **Expected result:** Hippocampus v1.0.0-RC approved or rejected with reasons.
- **Definition of Done:** Decision recorded.
- **Authority:** Documents 25,26
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

## P12-12 — Prepare controlled pilot configuration

- **Workstream:** Pilot
- **Priority:** Must
- **Status:** Not Started
- **Goal:** Deploy only after gate passes.
- **Build:** Configure invited users, quotas, monitoring thresholds, support/contact path, privacy/educational disclaimer and feedback/evaluation plan.
- **How it works:** PILOT-FREE remains controlled, non-commercial validation.
- **Dependencies:** Release gate
- **Tests / validation:** Pilot smoke test.
- **Expected result:** Environment is ready for real med-student use within known limits.
- **Definition of Done:** M5 evidence complete.
- **Authority:** Documents 22,23,26
- **Evidence / link:** _To be recorded during implementation_
- **Notes / blockers:** _None_

# Completion Evidence Standard

Useful evidence includes:
- pull request/commit;
- automated test result;
- CI run;
- architecture/security scan;
- migration number;
- API contract/example;
- screenshot/video for UX behavior;
- benchmark/evaluation report;
- load-test report;
- runbook result.

Do not mark a task Done with only a textual claim that it “works.”

# Change Governance

If implementation reveals a significant decision not already resolved by the Source of Truth:
1. Keep the task Blocked.
2. Identify the conflicting/ambiguous authoritative document.
3. Follow Document 27.
4. Create an ADR if required.
5. Patch affected Source-of-Truth documents if the accepted decision changes them.
6. Resume the task only after the decision is resolved.


## Private MVP decision — 2026-11-30

The owner approved the stage-preserving deterministic MCQ path and reconciliation of P8-01 through P8-03 from PRs #223–225 after mission demonstration. Prior P7-09-dependent merge restrictions are superseded. Current implementation, validation and review status must be tracked separately.
