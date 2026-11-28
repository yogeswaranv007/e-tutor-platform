# E-Tutor — Current Status & Product Roadmap

## 1. Honest Module-by-Module Status

| Module | Expected Functionality | Current Status | Missing Work | Priority |
|---|---|---|---|---|
| **Infrastructure & CI (Phase 0)** | Java 25, Spring Boot 4.1, Docker Compose (Postgres 17 + Mailpit), Flyway `V1`, Testcontainers, GitHub Actions CI | **Complete & Verified** | None (`mvn -B verify` passes 9/9) | Done |
| **Auth & Security (Phase 1)** | Register, login, JWT (15 min), rotating `HttpOnly` refresh cookie + reuse detection, rate limiting, `/users/me` | **Complete & Verified** | User must set a valid Base64 `JWT_SECRET` in `backend/.env` for `mvn spring-boot:run`; Google OAuth optional/deferred | Done |
| **Design System & App Shell (Phase 1)** | Tailwind v4 tokens from Figma, Navbar, Footer, AuthModal, LandingPage (Prodigy-inspired interactive), code splitting | **Complete & Verified** | Playwright visual comparison against extracted Figma frames; replace placeholder warm-up quiz data with live API later | Done |
| **Profiles & Media (Phase 2)** | Student/Tutor profile CRUD, subjects, Cloudinary/R2 avatar upload | **Not Started** | `V2` migration, entities/DTOs/controllers, `FileStorageProvider`, `ProfilePage.tsx` | **P1 (Next)** |
| **Availability & Search (Phase 3)** | Tutor 1-hr slots, PostgreSQL FTS + filters + keyset pagination | **Not Started** | `V3` migration, GIN index, `FindTutorsPage`, `TutorDetailPage`, `TutorAvailabilityPage` | **P1** |
| **Booking & Holds (Phase 4)** | Race-safe booking, `PENDING_PAYMENT` hold expiry + scheduled release, concurrency test | **Not Started** | `V4` migration, `@Version` + partial unique index, concurrency test, `BookSessionPage` | **P1** |
| **Razorpay Payments (Phase 5)** | Order creation, server-side signature check, idempotent webhooks and refunds | **Implementation and application verification complete** | Provider delivery attempt history for `U5fUqEnxoTuUmI` remains unverified. The owner accepted this limitation for Phase 6. | Done |
| **Dashboards & JaaS Video (Phase 6)** | PostgreSQL-backed student and tutor dashboards, private video and lesson completion | **Implemented and locally verified** | JaaS console configuration and a two-participant live media check. See the [setup guide](docs/JAAS_SETUP.md). | **P2** |
| **Assignments (Phase 7)** | Tutor create/grade, student submit file | **Not Started** | `V6`/`V7` migration, assignment/submission APIs & pages | **P2** |
| **Real-Time Chat (Phase 8)** | WebSocket/STOMP 1-on-1 chat with history | **Not Started** | Broker-relay abstraction, `conversations`/`messages`, `ChatsPage` | **P2** |
| **Subscriptions, Reviews, Email (Phase 9)** | Plans, subscriptions, post-session reviews, Mailpit/SMTP reminders | **Not Started** | `V9` migration, `@Scheduled` reminders, Admin UI (`/admin`) | **P2** |
| **3D Hero, Polish & A11y (Phase 10)** | Lazy R3F 3D scene (device/motion gated), About/Refund pages, Lighthouse `>= 90` | **Not Started** | R3F scene + fallback, full About/Refund content, Lighthouse audit | **P3** |
| **Scale, Redis, k6 & Deploy (Phase 11)** | Redis cache/rate-limiter, k6 load tests, Docker images, hosting | **Not Started** | Redis adapter, k6 scripts, free-tier hosting confirmation | **P3** |

---

## 2. Current Issues, Technical Debt & Placeholders

1. **Local `.env` Blocker for `mvn spring-boot:run`:** `backend/.env` still has the placeholder `JWT_SECRET=replace_with_at_least_256_bit_base64_encoded_secret_key_for_hs256`, which causes `JwtService` to fail at startup with `Illegal base64 character: '_'`. Replacing it with a real 256-bit+ Base64 secret resolves this immediately.
2. **Mock / Placeholder UI Elements:**
   - `LandingPage.tsx` uses static `SAMPLE_CHALLENGES` and category tutor counts (`"24 Tutors"`, etc.) — these should be wired to real subject/tutor counts in Phase 3.
   - `/chats` still renders `PlaceholderPage.tsx`.
3. **Pending Decisions / Ambiguities:**
   - Replacement strategy for unlicensed Figma stock/celebrity photos (*Megan Fox, Ana de Armas, Sydney Sweeney, Jesse Pinkman, Saul Goodman, Gus Fring*).
   - Whether to enable Google OAuth (`screen_06`–`09`) later.
   - Hosting/DB free-tier selection in Phase 11 (must web-search current limits and ask user before creating accounts).

---

## 3. Separated Product Roadmap

1. **Original Core Requirements:** Auth (`STUDENT`/`TUTOR`/`ADMIN`), Profiles + avatars, Availability, Tutor search, Race-safe Booking, Razorpay Payments, Dashboards + JaaS Video, Assignments, STOMP Chat, Subscriptions, Reviews, Email notifications/reminders.
2. **Additional Requirements Discussed Later:** Autonomous phase-by-phase delivery with docs updates; Figma pixel-faithful extraction + Tailwind v4 tokens; Prodigy-inspired interactive Landing Page; Caffeine-behind-interface -> Redis caching; R3F 3D hero scene (device/motion gated); k6 load testing; `< 170 KB` gzipped initial JS budget & Lighthouse `>= 90`.
3. **Essential Remaining Features:** Live JaaS verification and the Phase 7–9 workflows below.
4. **Recommended Enhancements (Optional, Not Original User Requirements):** Playwright visual regression suite in CI; Admin audit log.
5. **Optional Future Features (Not Requested):** AI study assistant / RAG / automated quiz generation.
