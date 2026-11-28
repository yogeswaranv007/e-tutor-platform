# E-Tutor — Product Requirements Document (PRD)

> **Document Purpose:** Complete product identity, problem statement, proposed solution, user roles, and functional/non-functional requirements for migrating **E-Tutor** (`d:\project\etutor-spring`) from Google Antigravity to OpenAI Codex in VS Code.
>
> **Epistemic Labels:** Throughout this document, facts are tagged as **Confirmed** (directly observed in codebase, Figma PDF, or user prompts), **Inferred** (logically derived from context), or **Unknown** (not present in available records).

---

## 1. Project Identity & Overview

### Confirmed Facts
- **Name:** E-Tutor
- **Category / Domain:** EdTech — Subscription- and session-based live one-on-one online tutoring marketplace and learning management platform.
- **Origin & Evolution:**
  1. **Original Project (`d:\project\etutor` — read-only legacy):** Built initially on the MERN stack (MongoDB, Express 4, React 18, Vite 5, Node.js) with `JWT` auth, `Jitsi Meet` video (`meet.jit.si`), `PayPal` / `Google Pay` / card UI, and plain CSS modules.
  2. **Current Project (`d:\project\etutor-spring` — active rebuild):** A ground-up rebuild initiated on **2026-11-25** by a final-year IT student aiming to become a Spring Boot backend developer and to build a production-grade, horizontally scalable, portfolio-ready full-stack platform using **Java 25 + Spring Boot 4.1 + PostgreSQL + Flyway + React 19 + TypeScript + Tailwind CSS v4**.
- **Primary Objective:** Connect students with verified human tutors for live 1-on-1 video sessions, structured scheduling, Razorpay-powered payments/subscriptions, assignments, real-time chat, and post-session reviews.
- **Target Audience:**
  - **Software Architect / Technical Interviewer:** Clean modular monolith (`com.etutor.*`), stateless JWT + rotating `HttpOnly` refresh token with reuse detection, race-safe booking (DB constraints + optimistic locking + hold expiry), server-side Razorpay webhook verification, keyset pagination, Caffeine/Redis caching, and k6 load-tested performance.
  - **College Project Evaluator:** Complete end-to-end SDLC, Figma-faithful UI, Flyway schema migrations, Testcontainers integration tests, OpenAPI docs, and clear architectural documentation.
  - **Potential Investor / End User:** Dual monetization (pay-per-session + recurring subscription plans), low-friction tutor discovery, interactive warm-up onboarding (inspired by Prodigy Math), and integrated classroom tools (video, chat, assignments).

### Unknown
- Whether E-Tutor was originally submitted for a specific named college competition or external hackathon (no competition/course code is recorded in either repository).

---

## 2. Original Problem Statement

### Original Official Statement Status
- **Unknown:** No verbatim official problem statement document (e.g. a college synopsis PDF or hackathon prompt) exists in `d:\project\etutor` or `d:\project\etutor-spring`.

### Reconstructed Problem Statement (Inferred from User Prompts, Figma Design, and Legacy/New Implementations)
1. **Background & Context:** Students seeking personalized academic or technical help (e.g., Algebra, Calculus, Python, Java, Web Development) often struggle to find vetted one-on-one tutors with transparent pricing, real-time availability, and an integrated learning workspace.
2. **Problems Faced by Users:**
   - **Students:** Fragmented workflow — finding a tutor on one platform, negotiating times over WhatsApp/email, paying via untrusted links, joining a separate Zoom/Meet link, and tracking homework/feedback in scattered folders.
   - **Tutors:** Manual scheduling conflicts (double-booking), chasing payments, no centralized place to publish open slots, assign/grade homework, or track earnings.
   - **Platform Reliability (Legacy MERN Pain Points):** The original MERN prototype relied on client-side state, lacked race-safe booking locks, lacked server-verified payment webhooks, and needed a strongly typed, horizontally scalable backend.
3. **Why Existing Solutions Are Insufficient:** Generic video tools (Zoom/Meet) lack tutor discovery, slot booking, payments, and assignments; large MOOCs (Coursera/Udemy) are pre-recorded rather than live 1-on-1; ad-hoc tutoring lacks structured subscriptions, hold-expiry protection, and verified reviews.
4. **Why Worth Solving:** Unifying discovery, race-safe booking, payments, live video, assignments, chat, and subscriptions into one cohesive platform eliminates friction for both learners and independent educators.

---

## 3. Proposed Solution

### Confirmed Architecture & Workflow
E-Tutor solves this through a **single unified web platform** (`frontend/` + `backend/`):
1. **Discovery & Onboarding:** Public landing page with instant subject search, interactive warm-up challenges (Prodigy-inspired), role-tailored steps (*For Students*, *For Tutors*, *For Parents*), categories, and pricing tiers.
2. **Secure Identity & Profiles:** Role-based accounts (`STUDENT`, `TUTOR`, `ADMIN`) with 15-minute in-memory JWT access tokens and rotating `HttpOnly` refresh cookies. Students and tutors maintain profiles with Cloudinary/storage-backed avatars.
3. **Structured Availability & Search:** Tutors publish non-overlapping 1-hour availability slots. Students search tutors using PostgreSQL full-text search + multi-criteria filters (subject, language, price range, experience) with keyset pagination.
4. **Race-Safe Booking & Hold Expiry:** Selecting a slot creates a `PENDING_PAYMENT` booking hold with `expires_at` and a DB unique constraint (`tutor_id, slot_date, start_time` for active bookings) + optimistic locking (`@Version`), preventing double-booking under concurrent load. Unpaid holds are automatically released by a scheduled job.
5. **Verified Payments & Subscriptions:** Razorpay orders + server-side HMAC signature verification + idempotent webhooks confirm bookings or activate subscription plans (stored in integer paise/cents — no floating point).
6. **Live Classroom & Post-Session Loop:**
   - **Video:** `VideoProvider` abstraction backed by JaaS (Jitsi as a Service) issuing short-lived JWTs **only** to the booked student and tutor.
   - **Assignments & Chat:** Tutors create assignments; students upload solutions; tutors grade them. Both communicate in real time via WebSocket/STOMP chat with persisted history.
   - **Reviews & Notifications:** Students rate tutors after `COMPLETED` sessions; automated emails confirm bookings and send pre-session reminders.
7. **AI Involvement:** **None.** E-Tutor is strictly a **human-to-human live tutoring platform**. No AI/LLM features are currently implemented or part of the 11-phase plan.

---

## 4. User Roles & Journeys

| Role | Responsibilities & Permissions | Primary Workflow |
|---|---|---|
| **PUBLIC (Unauthenticated)** | Browse landing page, try interactive warm-up challenges, search/view tutor profiles & availability, read About & Refund Policy | Visit `/` -> search subject -> browse `/tutors` -> click `Sign up` or `Log in` |
| **STUDENT** | Manage student profile & avatar; search tutors; book slots; pay via Razorpay or active subscription; join authorized JaaS video rooms; submit assignments; chat with tutors; leave reviews on `COMPLETED` sessions | Register (`STUDENT`) -> complete profile -> search `/tutors` -> book slot -> pay -> join video session -> submit assignment -> rate tutor |
| **TUTOR** | Manage tutor profile, specializations, hourly rate, experience, and avatar; publish/delete availability slots; view booked sessions; cancel within policy; join authorized video rooms; create & grade assignments; chat with students; view earnings stats | Register (`TUTOR`) -> set profile & subjects -> publish availability -> accept bookings -> teach live -> create/grade assignments -> track earnings |
| **ADMIN** | Manage users (enable/disable), verify/manage tutor accounts, CRUD subscription plans, view platform metrics | Login (`ADMIN`) -> `/admin` -> manage users, plans, and platform health |

---

## 5. Non-Functional Requirements (Confirmed from User Instructions)

- **Security:** Stateless REST API; access token in JS memory only (never `localStorage`); refresh token in `HttpOnly`, `SameSite=Lax`, `Secure` (prod) cookie, SHA-256 hashed in DB with family-wide reuse detection; BCrypt (cost 12); rate limiting on auth & booking endpoints; never trust client-sent user IDs (derive from `SecurityContext`).
- **Performance & Scale:**
  - Backend: Java 25 virtual threads enabled, `open-in-view: false`, keyset pagination, no N+1 queries, Caffeine cache behind interface (Redis-ready in Phase 11), k6 load tests for search, login, and booking.
  - Frontend: Initial JS `< ~170 KB` gzipped (currently `128.37 KB` gzipped), Lighthouse mobile `>= 90`, LCP `< 2.5 s`, route-level code splitting, AVIF/WebP images, self-hosted subsetted fonts, skeleton loaders instead of spinners, 3D hero scene lazy-loaded and gated on device/reduced-motion (Phase 10).
- **Quality & Testing:** Flyway migrations (`ddl-auto: validate`), RFC 9457 `ProblemDetail` errors, OpenAPI docs, Testcontainers (`postgres:17-alpine`) integration tests for every endpoint, negative + concurrency tests for auth/booking/payment, Playwright visual checks against Figma exports.
