# E-Tutor — Technical Architecture & Codebase Map

## 1. Technology Stack (Confirmed in `backend/pom.xml` & `frontend/package.json`)

| Layer | Technology | Version | Why Selected | Status |
|---|---|---|---|---|
| **Language (Backend)** | Java (Temurin LTS) | `25` (`25.0.5.1`) | Virtual threads, `record` DTOs, pattern matching, enterprise standard | **Active & Verified** |
| **Framework (Backend)** | Spring Boot | `4.1.0` | Modular starters (`webmvc`, `flyway`, `webmvc-test`), ProblemDetail, Security 7 | **Active & Verified** |
| **Build Tool** | Apache Maven | `3.9.16` | Standard Java dependency/lifecycle management + CI caching | **Active & Verified** |
| **Database** | PostgreSQL | `17-alpine` | ACID transactions, partial unique indexes, `LOWER()` functional indexes, FTS | **Active & Verified** |
| **Migrations** | Flyway | `12.4.0` (Boot managed) | Deterministic versioned SQL (`ddl-auto: validate`) | **Active & Verified** |
| **Auth / JWT** | JJWT (`io.jsonwebtoken`) | `0.12.6` | Clean HS256 JWT signing/parsing; paired with BCrypt(12) + opaque `HttpOnly` refresh tokens | **Active & Verified** |
| **Mapping** | MapStruct + Lombok | `1.6.3` / Boot managed | Compile-time zero-reflection DTO mapping | **Active & Verified** |
| **Cache / Rate Limit** | Caffeine (`RateLimiter`) | Boot managed | Bounded in-memory rate limiting now; behind interface for Redis swap in Phase 11 | **Active & Verified** |
| **API Docs** | springdoc-openapi | `3.2.1` | Spring Boot 4 compatible Swagger UI (`/swagger-ui.html`) | **Active & Verified** |
| **Backend Testing** | JUnit 5, MockMvc, Testcontainers | Testcontainers `2.0.5` | Real `postgres:17-alpine` integration tests (`AbstractIntegrationTest`) | **Active & Verified** |
| **Payments (Planned)** | `razorpay-java` | `1.4.8` | Dependency in `pom.xml`; integration in Phase 5 | **Configured in POM** |
| **Media (Planned)** | `cloudinary-http45` | `1.39.0` | Dependency in `pom.xml`; integration in Phase 2 | **Configured in POM** |
| **Frontend Core** | React + TypeScript + Vite | `19.1.0` / `5.8.3` / `6.4.6` | Fast HMR, strict typing, route-level code splitting | **Active & Verified** |
| **Styling & Fonts** | Tailwind CSS v4 + `@fontsource/poppins` | `4.1.7` / `5.2.5` | `@theme` design tokens, Latin-subsetted self-hosted font | **Active & Verified** |
| **State & Data** | Zustand + TanStack Query + Axios | `5.0.5` / `5.76.1` / `1.9.0` | In-memory access token store + 401 silent refresh interceptor | **Active & Verified** |
| **Forms & Motion** | React Hook Form + Zod + Motion | `7.56.4` / `3.25.28` / `12.12.1` | Lazy-loaded inside `AuthModal.tsx` (`70.80 kB` gzipped) | **Active & Verified** |
| **Local Dev Infra** | Docker Compose | Postgres 17 + Mailpit `v1.34.0` | Isolated local DB (port `5433` via `.env`) + SMTP capture (`1025`/`8025`) | **Active & Verified** |

---

## 2. System Architecture Diagram

```mermaid
flowchart LR
    User["Browser (React 19 + Vite)"] -->|HTTPS / REST + HttpOnly Cookie| API["Spring Boot 4.1 API (:8080)"]
    User -.->|Phase 8: WS/STOMP| API
    API -->|JWT Auth Filter| Sec["Spring Security (Stateless)"]
    API -->|RateLimiter| Caf["Caffeine Cache"]
    API -->|JPA + Flyway| PG[("PostgreSQL 17 (:5433)")]
    API -.->|Phase 2| Media["Cloudinary / R2"]
    API -.->|Phase 5| Rzp["Razorpay Sandbox"]
    User -->|Phase 6: authorized video embed| JaaS["JaaS (Jitsi Video)"]
    API -.->|Phase 9| Mail["Mailpit / SMTP (:1025)"]
```

---

## 3. Folder & File Execution Map (`d:\project\etutor-spring`)

### Phase 4 booking architecture

- `booking/BookingService` locks the student and tutor rows, checks idempotency, expires relevant stale holds, and recalculates the chosen slot and quote in one PostgreSQL transaction. Tutor schedule and profile updates take the same tutor lock.
- `booking/BookingRepository` provides participant-scoped reads and a conflict source for availability. The database enforces half-open tutor ranges including buffer and student ranges for lesson time.
- `booking/BookingLifecycle` exposes internal verified-payment and completion transitions. A payment transition locks the booking row and checks time against the PostgreSQL clock. A scheduled worker releases expired holds in bounded, non-blocking batches.
- The frontend adds a reservation review to tutor detail and protected booking list and detail screens linked from both dashboards.

### Root & CI
- [.gitignore](file:///d:/project/etutor-spring/.gitignore) — Excludes `.env`, `backend/target/`, `frontend/node_modules/`, `frontend/dist/`.
- [.github/workflows/ci.yml](file:///d:/project/etutor-spring/.github/workflows/ci.yml) — GitHub Actions CI (JDK 25 Temurin, runs `mvn -B verify` in `backend/`).
- [design/](file:///d:/project/etutor-spring/design) — Figma PDF (`Subscription based Live one-on-one tutoring web.pdf`, 43 screens) + 11 exported icon/avatar/rect assets.
- [docs/](file:///d:/project/etutor-spring/docs) — `ARCHITECTURE.md`, `DECISIONS.md`, `API.md`, `INTERVIEW_NOTES.md`, `design/SCREENS.md`, `design/TOKENS.md`.

### Backend (`backend/src/main/java/com/etutor/`)
- `ETutorApplication.java` — Entry point with `@EnableConfigurationProperties(AppProperties.class)`.
- `common/config/AppProperties.java` — Typed `@ConfigurationProperties(prefix = "app")` record (`jwt`, `cors`, `cookie`).
- `common/config/OpenApiConfig.java` — OpenAPI metadata + `bearerAuth` security scheme.
- `common/exception/GlobalExceptionHandler.java` — `@RestControllerAdvice` returning RFC 9457 `ProblemDetail` for `ApiException` subclasses, Jakarta validation errors, Spring Security `401`/`403`, and `DataIntegrityViolationException`.
- `common/ratelimit/RateLimiter.java` & `CaffeineRateLimiter.java` — Bounded sliding-window rate limiter (`100_000` keys max).
- `user/Role.java`, `User.java`, `UserRepository.java`, `UserMapper.java`, `UserService.java`, `UserController.java` — User domain (`GET /api/v1/users/me`).
- `auth/RefreshToken.java`, `RefreshTokenRepository.java` — Refresh token persistence + bulk family/user revocation queries.
- `auth/AuthService.java` — Registration, login, SHA-256 refresh token hashing, rotation, and family-wide reuse detection (`@Transactional(noRollbackFor = UnauthorizedException.class)`).
- `auth/AuthController.java` — `/api/v1/auth/{register,login,refresh,logout}` with `ResponseCookie` (`HttpOnly`, `SameSite=Lax`, `Path=/api/v1/auth`) and IP rate limiting (`20 req/min`).
- `auth/security/*` — `JwtService`, `JwtAuthenticationFilter` (`OncePerRequestFilter`), `CustomUserDetailsService`, `JwtUserPrincipal`, `SecurityConfig` (delegating `401`/`403` to `HandlerExceptionResolver`).

### Backend Tests (`backend/src/test/java/com/etutor/`)
- `AbstractIntegrationTest.java` — Singleton `postgres:17-alpine` Testcontainer (`@ServiceConnection`).
- `ETutorApplicationTests.java` — Context + Flyway + Hibernate `validate` smoke test.
- `auth/AuthControllerIntegrationTest.java` — Register, `ADMIN` rejection, case-insensitive `409`, login, refresh rotation, reuse detection, logout.
- `user/UserControllerIntegrationTest.java` — `/users/me` `401` vs `200`.
- `auth/security/JwtServiceTest.java` & `common/ratelimit/CaffeineRateLimiterTest.java` — Fast unit tests.

### Frontend (`frontend/src/`)
- `index.css` — Tailwind v4 `@theme` tokens + Latin-subsetted `@fontsource/poppins`.
- `stores/authStore.ts` — In-memory Zustand store (`accessToken`, `user`, `initialized`).
- `lib/api.ts` — Axios instance (`withCredentials: true`), Bearer request interceptor, single-flight 401 refresh-and-retry interceptor, `ProblemDetail` error extractor.
- `components/layout/Navbar.tsx` & `Footer.tsx` — Responsive `#172138` app shell.
- `components/auth/AuthModal.tsx` & `ProtectedRoute.tsx` — Lazy-loaded Zod + React Hook Form modal and route guard.
- `pages/LandingPage.tsx` — Interactive hero warm-up challenge, search bar, role switcher (`For Students`/`For Tutors`/`For Parents`), categories, and Monthly/Quarterly pricing toggle.
- `pages/DashboardPage.tsx` — Role-scoped scheduled and recent booking summaries, with net collections for tutors.
- `pages/VideoSessionPage.tsx` — Checks admission through Spring Boot, then mounts the JaaS iframe after user action. The backend `session` module signs short-lived room-specific JWTs. The `dashboard` module reads from booking and payment services.
