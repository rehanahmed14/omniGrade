# omniGrade

**Beyond Marks. Towards Understanding.**

omniGrade is an AI-assisted multimodal and interactive formative evaluation platform for STEM, Computer Science, Engineering, and Design education. It interprets handwritten answers and technical diagrams, evaluates submissions against versioned teacher-defined rubrics, supports Socratic Practice Lab pre-grading, and lets students defend deductions while keeping teachers in full control of official grades.

## Current Status

**Phases 0–5 Complete** (See [docs/DEVELOPMENT_PROGRESS.md](docs/DEVELOPMENT_PROGRESS.md) and [docs/API_DOCUMENTATION.md](docs/API_DOCUMENTATION.md))

- **Phase 0:** Multimodal AI feasibility harness & live Gemini benchmark (**GO** — 97.78% teacher agreement, 99.44% repeat consistency).
- **Phase 1:** Auth (JWT, Teacher/Student), Classes, Join Codes, Assignments, Questions, and Immutable Versioned Rubrics.
- **Phase 2:** Student Submissions (PNG/JPEG/WEBP/PDF), Local Storage, Async Gemini Vision Evaluation, and Teacher Manual Review.
- **Phase 3:** Defend Your Answer workflow and Immutable Grade Audit History.
- **Phase 4:** Practice Lab (Socratic Pre-Grading with progressive hints).
- **Phase 5:** Class Analytics and CSV Gradebook Export.

## Project Structure

```text
omniGrade/
├── backend/              # Spring Boot 3.5.7 API (Java 21 target, Flyway, JPA, H2/PostgreSQL)
├── frontend/             # React 19 + TypeScript + Vite web application
├── phase0-eval/          # Standalone multimodal AI feasibility & benchmark harness
├── docs/
│   ├── PRD.md
│   ├── API_DOCUMENTATION.md
│   ├── AI_FEASIBILITY_REPORT.md
│   └── DEVELOPMENT_PROGRESS.md
├── .env.example
└── README.md
```

## Quickstart (Local Development)

1. **Configure environment**
   - Copy `.env.example` to `.env` and set `GEMINI_API_KEY`.
2. **Start the Backend** (`http://localhost:8080`, defaults to H2 `dev` profile)
   ```powershell
   cd backend
   mvn spring-boot:run
   ```
   *(To run against PostgreSQL, set `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, and `--spring.profiles.active=prod`.)*
3. **Start the Frontend** (`http://localhost:5173`, proxies `/api` to `:8080`)
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
4. **Run Tests**
   - Backend integration tests: `cd backend; mvn test`
   - Frontend production build: `cd frontend; npm run build`
   - Phase 0 validator tests: `.\phase0-eval\.venv\Scripts\python.exe -m pytest phase0-eval\tests\test_validator.py`
