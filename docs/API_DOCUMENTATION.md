# omniGrade — API Documentation

**Base Path:** `/api/v1`  
**Status:** Phases 1–5 Implemented

## Authentication & Health
- `GET /api/v1/health` — Public health check (`{ status: "UP", service: "omnigrade-backend" }`).
- `POST /api/v1/auth/register` — Register `TEACHER` or `STUDENT` (`email`, `password`, `fullName`, `role`). Returns `{ accessToken, user }`.
- `POST /api/v1/auth/login` — Authenticate with `email` and `password`. Returns `{ accessToken, user }`.
- `GET /api/v1/auth/me` — Return the authenticated user profile.

## Classes & Enrollments
- `GET /api/v1/classes` — List classes owned (teacher) or joined (student).
- `POST /api/v1/classes` — Teacher creates a class (`name`, `courseCode`), generating a unique `joinCode`.
- `POST /api/v1/classes/join` — Student enrolls in a class using `joinCode`.
- `GET /api/v1/classes/{classId}` — Get class details (owner teacher or enrolled student).
- `GET /api/v1/classes/{classId}/students` — Teacher lists enrolled students.

## Assignments
- `GET /api/v1/classes/{classId}/assignments` — List assignments (teachers see all; students see only `published: true`).
- `POST /api/v1/classes/{classId}/assignments` — Teacher creates an assignment (`title`, `description`, `dueAt`, `published`).
- `GET /api/v1/assignments/{assignmentId}` — Get assignment details.
- `PATCH /api/v1/assignments/{assignmentId}/publish` — Teacher toggles `{ published: boolean }`.

## Questions & Versioned Rubrics
- `GET /api/v1/assignments/{assignmentId}/questions` — List ordered questions for an assignment.
- `POST /api/v1/assignments/{assignmentId}/questions` — Teacher adds a question (`title`, `promptText`, `questionType`, `maxMarks`, optional `orderIndex`).
- `GET /api/v1/questions/{questionId}` — Get question details.
- `GET /api/v1/questions/{questionId}/rubrics` — List all immutable rubric versions for a question (newest first).
- `GET /api/v1/questions/{questionId}/rubrics/active` — Get the currently active rubric version.
- `POST /api/v1/questions/{questionId}/rubrics` — Teacher creates a new immutable rubric version (`notes`, `criteria[]`). Validates `sum(criteria.maxMarks) == question.maxMarks`, increments `versionNumber`, and sets it active.
- `POST /api/v1/questions/{questionId}/rubrics/{versionNumber}/activate` — Teacher activates a specific rubric version.

## Student Submissions, Async Evaluation & Manual Review (Phase 2)
- `POST /api/v1/questions/{questionId}/submissions` (`multipart/form-data`: `files[]`, optional `notes`) — Student uploads PNG/JPEG/WEBP/PDF answer files, pins the active rubric version, and queues an async Gemini evaluation job.
- `GET /api/v1/assignments/{assignmentId}/submissions` — Teacher lists all submissions for an assignment; student lists their own submissions.
- `GET /api/v1/submissions/{submissionId}` — Get submission details, uploaded file metadata, job status, and AI/finalized evaluation.
- `GET /api/v1/submissions/{submissionId}/files/{fileId}` — Stream/download an uploaded submission file (authorized owner or class teacher).
- `POST /api/v1/submissions/{submissionId}/evaluate` — Re-queue an async AI evaluation job.
- `GET /api/v1/classes/{classId}/review-queue` — Teacher lists submissions in `NEEDS_MANUAL_REVIEW`, `EVALUATED`, or `FAILED` status.
- `POST /api/v1/submissions/{submissionId}/review` — Teacher submits criterion mark overrides (`criteria[]`, `teacherOverrideNotes`), recalculates `finalTotalMarks`, and transitions submission to `FINALIZED`.

## Defend Your Answer & Audit History (Phase 3)
- `GET /api/v1/submissions/{submissionId}/defense` — Get defense thread & messages for a submission.
- `POST /api/v1/submissions/{submissionId}/defense` — Student opens a defense thread within `DEFENSE_WINDOW_DAYS` (`7` days).
- `POST /api/v1/submissions/{submissionId}/defense/messages` — Student or teacher posts a message (enforces `DEFENSE_MAX_STUDENT_MESSAGES`, `5`).
- `POST /api/v1/submissions/{submissionId}/defense/resolve` — Teacher resolves defense (`approved`, `resolutionNotes`, optional `criteria[]` overrides) and logs an immutable audit entry.
- `GET /api/v1/submissions/{submissionId}/audit` — Get immutable grade audit history for a submission.

## Practice Lab — Socratic Pre-Grading (Phase 4)
- `POST /api/v1/questions/{questionId}/practice` — Student starts or retrieves an active Socratic practice session.
- `GET /api/v1/practice/{sessionId}` — Get practice session and attempt history.
- `POST /api/v1/practice/{sessionId}/attempts` — Student submits a draft answer and receives a progressive Socratic hint, misconceptions, and `readinessLevel`.

## Analytics & Gradebook Export (Phase 5)
- `GET /api/v1/classes/{classId}/analytics` — Teacher retrieves class enrollment, submission, review, defense, and average score metrics.
- `GET /api/v1/classes/{classId}/gradebook.csv` — Teacher exports the class gradebook as CSV.
