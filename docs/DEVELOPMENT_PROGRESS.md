# omniGrade — Development Progress

**Last Updated:** 2026-11-30  
**Current Phase:** Phases 0–5 Complete (**MVP + Expansion Implemented**)

## Completed Features
- **Phase 0:** Multimodal AI feasibility harness (`phase0-eval/`), 20-sample synthetic gold set, live Gemini benchmark (`gemini-3.5-flash-lite`, 97.78% teacher agreement, 99.44% repeat consistency, **GO**).
- **Phase 1 Backend (`backend/`):**
  - Spring Boot 3.5.7 (Java 21 target on JDK 27) + Spring Security JWT + Spring Data JPA + Flyway (`V1__init_phase1.sql`).
  - Default `dev` profile using H2 in PostgreSQL compatibility mode (`MODE=PostgreSQL`), plus PostgreSQL production configuration via `DATABASE_URL`.
  - Auth endpoints (`/api/v1/auth/register`, `/login`, `/me`), Classes & join-code enrollment, Assignments with publish toggle, Questions, and immutable Versioned Rubrics with sum-to-maxMarks validation.
  - End-to-end integration test (`Phase1IntegrationTest`).
- **Phase 1 Frontend (`frontend/`):**
  - React 19 + TypeScript + Vite application with Sign In / Register, Teacher & Student views for Classes, Assignments, Questions, and Versioned Rubrics.

- **Phase 2 Backend & Frontend:**
  - Flyway migration `V2__init_phase2.sql` (`submissions`, `submission_files`, `evaluations`, `evaluation_criteria`, `evaluation_jobs`).
  - `LocalStorageService` for validated PNG/JPEG/WEBP/PDF uploads & downloads.
  - `GeminiVisionEvaluator` + async `EvaluationJobService` with server-side mark recalculation and confidence/image-quality manual-review flagging.
  - `SubmissionController` & `ReviewController` + React UI for student uploads, evaluation status/feedback, and teacher manual-review overrides.

- **Phase 3 (Defend Your Answer & Audit History):**
  - Flyway `V3__init_phases_3_to_5.sql` (`defense_threads`, `defense_messages`, `grade_audit_logs`).
  - `DefenseController` & `AuditService` enforcing defense window, student message limit, teacher final resolution, and immutable grade audit trail.
- **Phase 4 (Practice Lab — Socratic Pre-Grading):**
  - `practice_sessions`, `practice_attempts`, `GeminiSocraticTutor`, and `PracticeController`.
- **Phase 5 (Analytics & Gradebook Export):**
  - `AnalyticsController` (`/analytics` metrics + `/gradebook.csv` export) and full React UI integration.

## Pending Features
- None (Phases 0–5 complete). Optional future work: PostgreSQL provisioning (`docker` / `psql`) when deploying to production.

## Known Issues & Environment Notes
- `docker` and `psql` are not installed on this machine; `backend/` defaults to `dev` profile (H2 PostgreSQL mode) until PostgreSQL is available.

## Database Changes
- `backend/src/main/resources/db/migration/V1__init_phase1.sql`: `users`, `classes`, `class_enrollments`, `assignments`, `questions`, `rubric_versions`, `rubric_criteria`.

## API Changes
- Implemented all Phase 1 `/api/v1` endpoints documented in `docs/API_DOCUMENTATION.md`.

## Test Results
- `backend`: `mvn test` — `Phase1IntegrationTest`, `Phase2IntegrationTest`, `Phase3To5IntegrationTest` passed (3/3).
- `frontend`: `npm run build` — `tsc -b && vite build` succeeded.
- `phase0-eval`: `pytest phase0-eval/tests/test_validator.py` — 3/3 passed.

## Next Development Tasks
1. Provision PostgreSQL for production (`--spring.profiles.active=prod`) and run end-to-end UAT with real student scripts.
