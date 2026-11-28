# E-Tutor — Complete Project Handover for OpenAI Codex

> **Read First, Codex:** This is the master intellectual and technical handover for **E-Tutor** (`d:\project\etutor-spring`), migrating development from Google Antigravity to OpenAI Codex in VS Code.
>
> **Critical Instructions for Codex:**
> 1. **Analyze the existing project first** before modifying any file. Preserve all working Phase 0 and Phase 1 implementations, tests, and conventions.
> 2. **Never modify `d:\project\etutor`** (the old MERN prototype) and never copy `.env` or `node_modules` from it.
> 3. **Never read, print, log, or commit `backend/.env`** or any secrets.
> 4. **Never edit an already-applied Flyway migration** (`V1__init_schema.sql`). Always add `V2__...`, `V3__...`, etc.
> 5. **Every phase must pass** `mvn -B verify` (with Testcontainers), `npm run typecheck`, `npm run lint`, `npm run build` (keeping initial JS `< ~170 KB` gzipped), and a smoke run before committing **one conventional local git commit per phase** (do not push without user permission).

---

## 1. Supporting Documentation Index
- [ETUTOR_PRODUCT_REQUIREMENTS.md](file:///d:/project/etutor-spring/ETUTOR_PRODUCT_REQUIREMENTS.md) — Identity, reconstructed problem statement, solution, user roles, NFRs.
- [ETUTOR_FEATURE_INVENTORY.md](file:///d:/project/etutor-spring/ETUTOR_FEATURE_INVENTORY.md) — Complete feature-by-feature inventory with status tags.
- [ETUTOR_TECHNICAL_ARCHITECTURE.md](file:///d:/project/etutor-spring/ETUTOR_TECHNICAL_ARCHITECTURE.md) — Tech stack, Mermaid architecture diagram, recursive file & execution map.
- [ETUTOR_DATABASE_AND_API_DOCUMENTATION.md](file:///d:/project/etutor-spring/ETUTOR_DATABASE_AND_API_DOCUMENTATION.md) — `V1` ER diagram, planned `V2`–`V9` schema, implemented & planned REST/WS APIs.
- [ETUTOR_CURRENT_STATUS_AND_ROADMAP.md](file:///d:/project/etutor-spring/ETUTOR_CURRENT_STATUS_AND_ROADMAP.md) — Honest status table, current blockers/placeholders, separated roadmap.
- Existing `docs/`: [ARCHITECTURE.md](file:///d:/project/etutor-spring/docs/ARCHITECTURE.md), [DECISIONS.md](file:///d:/project/etutor-spring/docs/DECISIONS.md), [API.md](file:///d:/project/etutor-spring/docs/API.md), [INTERVIEW_NOTES.md](file:///d:/project/etutor-spring/docs/INTERVIEW_NOTES.md), [SCREENS.md](file:///d:/project/etutor-spring/docs/design/SCREENS.md), [TOKENS.md](file:///d:/project/etutor-spring/docs/design/TOKENS.md).

---

## 2. Project Summary & History

- **What E-Tutor Is:** A subscription- and session-based live 1-on-1 human tutoring platform (EdTech). **There is no AI/LLM functionality** in E-Tutor.
- **History:**
  - *Original Prototype (`d:\project\etutor`, analyzed 2026-11-18):* MERN stack (MongoDB, Express 4, React 18, Jitsi Meet, PayPal/GPay).
  - *Current Rebuild (`d:\project\etutor-spring`, started 2026-11-25):* Standalone greenfield rebuild on **Java 25 + Spring Boot 4.1.0 + PostgreSQL 17 + Flyway + React 19 + TypeScript + Tailwind CSS v4** designed for horizontal scale, race-safe booking, and portfolio/interview rigor.
- **Git History on `main`:**
  - `b5e6229` — `feat(phase-1): auth backend, design system tokens, app shell, and auth UI`
  - `8243b75` — `feat(phase-1): add Prodigy-inspired interactive hero challenge, role tabs, and billing toggle`

---

## 3. Hard Architectural & Development Constraints

### Backend (`backend/`)
- Modular monolith, package-by-feature under `com.etutor.{auth,user,profile,availability,booking,payment,subscription,assignment,chat,notification,common}`.
- `Controller -> Service -> Repository`; entities never leave services; `record` DTOs + MapStruct; constructor injection only.
- PostgreSQL 17 + Flyway (`ddl-auto: validate`, `open-in-view: false`, virtual threads enabled).
- Stateless security: 15-min HS256 JWT + opaque `HttpOnly` refresh cookie (SHA-256 hashed in DB, `family_id` reuse detection); Caffeine rate limiting behind `RateLimiter` interface; RFC 9457 `ProblemDetail` errors.
- Spring Boot 4.1 specifics already solved in `pom.xml` / tests:
  - Modular starters: `spring-boot-starter-webmvc`, `spring-boot-starter-flyway`, `spring-boot-starter-webmvc-test`.
  - Testcontainers `2.0.5`: `testcontainers-junit-jupiter`, `testcontainers-postgresql`, `org.testcontainers.postgresql.PostgreSQLContainer` (singleton container in `AbstractIntegrationTest.java`).
  - Jackson 3 (`tools.jackson.databind.ObjectMapper`) in Spring Boot 4.1.

### Frontend (`frontend/`)
- React 19 + TypeScript + Vite 6 + Tailwind CSS v4 (`@theme` in `src/index.css`) + `@fontsource/poppins` (latin subset only).
- Access token **in memory only** (`useAuthStore` in Zustand); refresh via `HttpOnly` cookie.
- Performance budget: initial JS `< ~170 KB` gzipped (currently `128.37 kB` gzipped because `AuthModal` is lazy-loaded), route-level code splitting, skeleton loaders, AVIF/WebP images, no full-size Figma exports in `frontend/public`.
- UI inspiration: Figma canvas in `design/Subscription based Live one-on-one tutoring web.pdf` (43 screens mapped in `docs/design/SCREENS.md`) + Prodigy Math interactive onboarding patterns (`LandingPage.tsx`).

### Documentation Per Phase
Every completed phase must update `README.md`, `docs/ARCHITECTURE.md`, `docs/DECISIONS.md`, `docs/API.md`, and `docs/INTERVIEW_NOTES.md`, and end with a concise report (what was built, how to run it, what the user must do).

---

## 4. Current Blockers & User Action Required
1. **Before running `mvn spring-boot:run` locally:** The user must replace the placeholder `JWT_SECRET` in `backend/.env` with a valid 256-bit+ Base64 secret (e.g. via `[Convert]::ToBase64String((1..64 | ForEach-Object { Get-Random -Maximum 256 }))`). Note: `mvn -B verify` uses `application-test.yml` and already passes `9/9`.
2. **External Credentials Needed in Later Phases:** Ask the user before needing live keys for Cloudinary/R2 (Phase 2), Razorpay Sandbox (Phase 5), JaaS (Phase 6), or cloud hosting (Phase 11). Meanwhile, program behind interfaces (`FileStorageProvider`, `VideoProvider`, `RateLimiter`, `ChatBroker`).

---

## 5. Prioritized Next Steps for Codex

1. **Confirm Phase 1 runs locally** once user sets `JWT_SECRET` in `backend/.env` (`docker compose up -d && mvn spring-boot:run` + `npm run dev`).
2. **Phase 2 (Profiles + Avatar Upload):** `V2` migration (`student_profiles`, `tutor_profiles`, `subjects`, `tutor_subjects`), `FileStorageProvider` (Cloudinary + local/mock dev fallback), profile CRUD APIs + integration tests, `ProfilePage.tsx`.
3. **Phase 3 (Availability + Tutor Search):** `V3` migration (`availability_slots`, FTS `tsvector` + GIN index), keyset pagination, `FindTutorsPage.tsx`, `TutorDetailPage.tsx`, `TutorAvailabilityPage.tsx`.
4. **Phase 4 (Booking + Holds):** `V4` migration (`bookings` with `@Version`, `expires_at`, partial unique index), `@Scheduled` hold release, concurrency test, `BookSessionPage.tsx`.
5. **Phase 5 (Razorpay Payments + Webhooks):** `V5` migration (`payments` in integer paise), server-side signature verification, idempotent webhook handler, `CheckoutPage.tsx`.
6. **Phases 6–11:** Dashboards + JaaS Video -> Assignments -> STOMP Chat -> Subscriptions, Reviews, Email Reminders -> 3D Hero & A11y -> Redis, k6 load tests, Docker/CI/CD & Deployment.
