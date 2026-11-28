# E-Tutor Initial Codebase Audit

Audit date: 2026-11-27 (Asia/Calcutta)

## Executive summary

E-Tutor is a human-to-human, live one-on-one tutoring marketplace. The current repository is a clean Phase 1 foundation, not yet a complete marketplace. It contains a Spring Boot modular monolith, a React single-page application, secure access/refresh-token authentication, a PostgreSQL auth schema, an interactive landing page, and a minimal authenticated dashboard. Profiles, discovery, availability, booking, payments, classrooms, assignments, chat, subscriptions, reviews, notifications, and administration are not implemented yet.

The six Antigravity handover documents are useful planning inputs, but their status claims require runtime verification. All six were untracked at audit start and were preserved. The active Git history contains the two documented Phase 1 commits (`b5e6229`, `8243b75`).

## Product and user journeys

The product is intended to consolidate tutor discovery, scheduling, payment, live teaching, communication, coursework, and learning history. The eventual core journey is: a student registers, completes a profile, finds a tutor, chooses a server-validated slot, creates a temporary booking hold, pays, receives a confirmed booking, joins an authorized classroom, completes follow-up work, and can review the tutor after completion. Tutors need the corresponding profile, availability, teaching, assignment, feedback, and earnings workflows. Administrators need backend-enforced operational controls.

Today, only registration/login/session refresh/logout and `/users/me` are end-to-end database-backed. Public tutor links and chat routes are placeholders. The dashboard displays real identity data but no marketplace activity.

## Architecture found

- Backend: Java 25, Spring Boot 4.1.0, Maven, package-by-feature modular monolith, Spring MVC/Security/Data JPA, PostgreSQL, Flyway, JJWT, MapStruct, Caffeine, OpenAPI, Mail, WebSocket, Razorpay, and Cloudinary dependencies.
- Frontend: React 19, TypeScript 5.8, Vite 6, Tailwind CSS 4, TanStack Query, Zustand, Axios, React Hook Form, Zod, Motion, and self-hosted Poppins.
- Data: `V1__init_schema.sql` contains only `users` and `refresh_tokens`, with case-insensitive identity uniqueness and refresh-token family indexes.
- Infrastructure: Docker Compose defines PostgreSQL 17 and Mailpit. GitHub Actions currently verifies only the backend; frontend checks are absent from CI.
- State boundaries: access tokens stay in Zustand memory; the opaque refresh token is stored as a SHA-256 hash server-side and sent as an HttpOnly cookie.

## Verified implementation

### Authentication and security

- Student and tutor self-registration; ADMIN self-registration is rejected.
- Login by case-insensitive email or username through Spring Security.
- Fifteen-minute HS256 access tokens and opaque rotating refresh tokens.
- Refresh-token family revocation on reuse detection.
- BCrypt password hashing, stateless request authentication, role authorities, CORS configuration, and consistent ProblemDetail errors.
- In-memory per-key Caffeine rate limiting for public auth endpoints.
- `/api/v1/users/me` is authenticated and returns a DTO, not a JPA entity.

### Frontend

- Lazy-loaded auth modal and routes, in-memory auth store, single-flight access-token refresh, and protected-route support with optional roles.
- Responsive navigation/footer, reusable buttons/inputs/skeletons, design tokens, and an interactive landing page.
- Landing-page searches navigate to `/tutors`, but that destination is currently a placeholder.

## Build and test verification

- `npm run typecheck`: passed on 2026-11-27.
- `npm run lint`: passed on 2026-11-27.
- `npm run build`: passed on 2026-11-27; final bundle details are recorded in `CODEX_PROGRESS.md`.
- `mvn -B verify`: compilation and the three fast unit tests passed, but the overall run failed before integration assertions because Testcontainers could not find a running Docker engine. This is a local infrastructure blocker and does not prove the integration tests pass in the current environment.
- The handover's historical “9/9 passed” claim is therefore historical, not a fresh verification result.

## Configuration findings

- `backend/.env` exists, is ignored by `.gitignore`, and its `JWT_SECRET` is valid Base64 decoding to at least 256 bits. The secret value was not printed or recorded.
- The handover statement that the secret is still a placeholder is stale.
- `.env.example` intentionally contains placeholders and must never be used as production configuration.

## Gaps and technical debt

### Product gaps

- No profile tables, APIs, forms, subject catalogue, or media storage workflow.
- No tutor availability/search, scalable pagination, booking holds, database conflict enforcement, payments, dashboards, classrooms, assignments, chat, subscriptions, reviews, notifications, or admin operations.
- Password reset and email verification are listed in the expanded takeover requirements but are not part of Phase 1 and are not implemented.
- Landing categories, tutor counts, challenges, and pricing are static presentation data. They must not be described as live marketplace data.

### Engineering risks

- `AuthController` trusts `X-Forwarded-For` directly. In production, client IP resolution must trust forwarded headers only from a configured reverse proxy or rate limits can be bypassed/spoofed.
- The refresh cookie path is intentionally narrow and SameSite=Lax, but production deployment still needs an explicit CSRF/threat review for cookie-authenticated refresh/logout endpoints.
- Refresh-token rows accumulate after revocation/expiry; add retention cleanup before production scale.
- There is no account lockout or credential-stuffing protection beyond per-IP in-memory limits. Distributed limits are required when horizontally scaled.
- The frontend boot refresh uses a separate Axios call instead of the shared client; behavior is currently consistent but duplicated.
- Frontend CI, component tests, browser tests, accessibility audits, and visual regression are absent.
- External-provider dependencies are present before their adapters exist; credentials must remain optional until each provider is implemented.
- Docker is required for integration verification but was unavailable during this audit.

## Prioritized delivery plan

1. Establish Phase 2 profile schema, role-safe CRUD APIs, subject catalogue, and integration tests.
2. Add a storage-provider abstraction and safe avatar validation, with a local development adapter before any live provider credential is required.
3. Build the real profile-completion UI and connect it to the new APIs.
4. Implement tutor availability and discovery, including timezone rules, PostgreSQL search/indexing, filters, and keyset pagination.
5. Implement booking holds with database-enforced conflict prevention and concurrency tests before payment work.
6. Add Razorpay order/signature/webhook state handling and idempotency.
7. Build database-backed role dashboards and authorized JaaS classrooms.
8. Add assignments, chat, subscriptions/reviews/notifications, then the admin workspace.
9. Finish accessibility, performance, distributed infrastructure, CI/CD, load testing, and deployment documentation.

## Audit conclusion

The current foundation is small but directionally sound. Authentication should be extended rather than rewritten. The next critical path is profiles -> availability/search -> concurrency-safe booking -> verified payment. Those modules establish the marketplace's real business value and the data needed by later dashboards and classrooms.
