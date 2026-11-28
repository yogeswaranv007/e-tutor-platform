# E-Tutor — Complete Feature Inventory

> **Status Legend:**
> - **Fully implemented and verified:** Built, tested (automated tests/build passing), and verified in `d:\project\etutor-spring`.
> - **Implemented but not verified:** Code exists, not yet tested end-to-end.
> - **Partially implemented:** Some layers (e.g., UI shell or DB table) exist; core logic pending.
> - **Planned but not implemented:** Scheduled in Phases 2–11 of `d:\project\etutor-spring`.
> - **Discussed but not finalized:** Mentioned in design/Figma or conversation, pending confirmation.
> - **Deprecated or discarded:** Present in legacy MERN `d:\project\etutor` or raw Figma, intentionally replaced in `d:\project\etutor-spring`.

---

## 1. Authentication, Security & App Shell (Phase 1)

| Feature | Purpose & User | Inputs / Outputs | Backend / Frontend / DB Requirements | Status |
|---|---|---|---|---|
| **User Registration (`STUDENT` / `TUTOR`)** | Create account (`ADMIN` self-registration blocked) | In: `email`, `username`, `password`, `role` -> Out: `AuthResponse` + `HttpOnly` cookie (`201`) | `AuthController`, `AuthService`, `UserRepository`, `V1` `users` table (`uq_users_email_lower`, `uq_users_username_lower`), `AuthModal.tsx` | **Fully implemented and verified** |
| **Login (Email or Username)** | Authenticate existing user | In: `identifier`, `password` -> Out: `AuthResponse` + `HttpOnly` cookie (`200`) | `AuthController`, `CustomUserDetailsService`, `BCryptPasswordEncoder(12)`, `AuthModal.tsx` | **Fully implemented and verified** |
| **Rotating Refresh Token & Reuse Detection** | Keep session alive without `localStorage` tokens; revoke family on theft | In: `refresh_token` cookie -> Out: rotated cookie + new JWT (`200`) or `401` + family revocation | `AuthService.refresh()`, `RefreshTokenRepository`, `V1` `refresh_tokens` (`family_id`, SHA-256 `token_hash`), Axios 401 interceptor | **Fully implemented and verified** |
| **Logout** | End session & clear cookie | In: `refresh_token` cookie -> Out: `204` + `Max-Age=0` cookie | `AuthController.logout()`, `Navbar.tsx` | **Fully implemented and verified** |
| **Current User (`/users/me`)** | Fetch authenticated user from `SecurityContext` | In: `Bearer` JWT -> Out: `UserResponse` | `UserController`, `UserService`, `DashboardPage.tsx` | **Fully implemented and verified** |
| **Auth Rate Limiting** | Prevent brute-force on `/register`, `/login`, `/refresh` | In: Client IP -> Out: `429 ProblemDetail` after 20 req/min | `RateLimiter`, `CaffeineRateLimiter` | **Fully implemented and verified** |
| **Design System & App Shell** | Pixel-faithful Figma tokens, Navbar, Footer, Skeletons, Code Splitting | Tailwind v4 `@theme`, `@fontsource/poppins` (latin) | `index.css`, `Navbar.tsx`, `Footer.tsx`, `ProtectedRoute.tsx`, `Skeleton.tsx` | **Fully implemented and verified** |
| **Interactive Landing Page** | Hero search, Prodigy-inspired live warm-up quiz, Role tabs, Categories, Billing toggle | Interactive client state + navigation to `/tutors` | `LandingPage.tsx` | **Fully implemented and verified** |
| **Google OAuth Login/Signup** | Social login shown in Figma (`screen_06`–`09`) | OAuth2 redirect / token | Spring OAuth2 Client + Google credentials | **Discussed but not finalized** (omitted until OAuth credentials exist) |

---

## 2. Profiles & Media Uploads (Phase 2)

| Feature | Purpose & User | Inputs / Outputs | Requirements | Status |
|---|---|---|---|---|
| **Student Profile** | Manage full name, timezone, academic level, interests, preferences and subjects | Profile form and owner-only API | `student_profiles`, `student_preferred_subjects`, `ProfilePage.tsx` | **Fully implemented and verified** |
| **Tutor Profile** | Manage professional bio, qualifications, experience, expertise, languages, rate and subjects | Profile form and owner-only API | `tutor_profiles`, `tutor_subjects`, `ProfilePage.tsx` | **Fully implemented and verified** |
| **Subject catalogue** | List active subjects for profile editors | Public ordered response | `V2`, `GET /api/v1/subjects` | **Fully implemented and verified** |
| **Profile photo** | Upload, replace and read a private JPEG/PNG photo | Multipart -> normalized PNG | PostgreSQL default, configurable filesystem provider, `V2.1` | **Fully implemented and verified** |
| **Assignment file upload** | Attach coursework and submissions | Scheduled with assignments | Phase 7 | **Planned but not implemented** |

---

## 3. Availability & Tutor Search (Phase 3)

Phase 3 adds the persisted weekly and date-exception editor at `/availability`, a public tutor directory at `/tutors`, and tutor details with backend-calculated slots at `/tutors/:id`. See the [API reference](docs/API.md) and [verification log](CODEX_PROGRESS.md).

| Feature | Purpose & User | Inputs / Outputs | Requirements | Status |
|---|---|---|---|---|
| **Tutor Availability Management** | Edit weekly hours and date exceptions in the tutor’s timezone | Schedule with revision and configurable duration and buffer | `V3` schedules, days and windows, `TutorAvailabilityPage.tsx` | **Fully implemented and verified** |
| **Tutor Search & Discovery** | Browse, filter, sort and inspect tutor profiles and computed slots | Query params and keyset cursor | PostgreSQL full-text search, GIN index, `TutorDiscoveryPage.tsx` | **Fully implemented and verified** |
| **Booking conflict integration** | Filter slots against active reservations and buffers | `BookingConflicts` implemented by the booking repository | PostgreSQL-backed | **Implemented in Phase 4** |

---

## 4. Booking & Payments (Phases 4 & 5)

| Feature | Purpose & User | Inputs / Outputs | Requirements | Status |
|---|---|---|---|---|
| **Race-Safe Slot Booking & Holds** | Create an idempotent unpaid hold with database-backed expiry | Tutor, subject, selected instant and reviewed quote | `V4` range exclusion constraints, tutor and student locking, slot review and booking pages | **Implemented in Phase 4** |
| **Booking history and cancellation** | Both participants can inspect bookings and cancel eligible future holds or sessions | Booking ID and authenticated participant | Booking list and detail screens, audited transitions | **Implemented in Phase 4** |
| **Razorpay order and verification** | Backend-priced booking checkout and verified capture | Booking ID and signed callback | `V5`, provider adapter and React checkout | **Implemented, sandbox verification pending** |
| **Webhooks and refunds** | Idempotent events, late-capture refunds, and admin-reviewed cancellations | Signed webhook, refund request and approval | Transactional event record and durable refund queue | **Implemented, sandbox verification pending** |
| **Payment history and tutor collections** | Participant-scoped attempts, refund status and completed-session totals | Paginated transaction ledger | Checkout and payments pages | **Implemented in Phase 5** |
| **Legacy PayPal / Google Pay / Raw Card Form** | Present in legacy MERN `d:\project\etutor` and Figma `screen_18` | Card fields / PayPal SDK | Replaced by Razorpay Checkout for PCI compliance & prompt stack | **Deprecated or discarded** |

---

## 5. Dashboards, Video, Assignments & Chat (Phases 6, 7, 8)

| Feature | Purpose & User | Inputs / Outputs | Requirements | Status |
|---|---|---|---|---|
| **Student & Tutor Dashboards** | Scheduled and recent lessons, active holds, tutor net collections | Authenticated user -> role-specific PostgreSQL summary | `DashboardController`, `DashboardPage.tsx` | **Implemented and locally verified** |
| **Live Video Sessions (JaaS / Jitsi)** | Private one-to-one room with short-lived admission tokens for the booked participants and tutor-controlled completion | `bookingId` -> room and participant JWT, or updated booking after completion | `VideoProvider`, `JaasVideoProvider`, `VideoSessionPage.tsx`, booking lifecycle | **Implemented and locally verified. Live JaaS verification pending.** |
| **Assignments & Grading** | Tutor creates assignment; student submits file/answer; tutor grades (`TUTOR`/`STUDENT`) | Assignment DTO / submission file / grade -> Updated record | `V6`/`V7` `assignments`, `submissions`, `AssignmentsPage.tsx`, `AssignmentDetailPage.tsx` | **Planned but not implemented** |
| **Real-Time 1-to-1 Chat** | Live messaging over WebSocket/STOMP with persisted history (`STUDENT`/`TUTOR`) | STOMP message -> Persisted `messages` + broadcast | `spring-boot-starter-websocket`, broker-relay abstraction (in-memory now, Redis later), `conversations`, `messages`, `ChatsPage.tsx` | **Planned but not implemented** |

---

## 6. Subscriptions, Reviews, Notifications, 3D & Scale (Phases 9, 10, 11)

| Feature | Purpose & User | Inputs / Outputs | Requirements | Status |
|---|---|---|---|---|
| **Subscription Plans & Tracking** | Admin manages plans; students purchase & track remaining sessions/validity | `planId` -> Active `Subscription` | `subscription_plans`, `subscriptions`, Admin CRUD | **Planned but not implemented** |
| **Session Reviews & Ratings** | Student rates tutor after `COMPLETED` session (`STUDENT`) | `bookingId`, rating (1–5), comment -> `Review` | `reviews` table + unique `(booking_id)` | **Planned but not implemented** |
| **Email Notifications & Reminders** | Booking confirmation email + scheduled pre-session reminder | Booking event / cron -> Mailpit (dev) / SMTP | `spring-boot-starter-mail` + `@Scheduled` reminder | **Planned but not implemented** |
| **3D Hero Scene (React Three Fiber)** | Interactive 3D landing scene, lazy-loaded, disabled on low-end/small/`prefers-reduced-motion` | Viewport/device capability -> 3D canvas or static fallback | `@react-three/fiber` (Phase 10) | **Planned but not implemented** |
| **Performance, Redis, k6 & Deployment** | Shared Redis cache/rate-limiter, k6 load tests (search/login/booking), Docker images, CI/CD | k6 scripts -> p50/p95/p99 & RPS metrics | Redis, k6, Dockerfile, GitHub Actions CD | **Planned but not implemented** |
| **AI Chatbot / RAG / AI Grading** | Not in user requirements or 11-phase plan | — | — | **Not planned** (E-Tutor is human-tutoring only) |
