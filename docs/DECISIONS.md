# Technical Decisions

## Phase 0 & Phase 1

| Choice | Why It Beats Main Competitors |
|---|---|
| **Java 25 + Spring Boot 4.1 + Virtual Threads** | Mature enterprise ecosystem, strong typing, Spring Security, and virtual threads handle high I/O concurrency (DB/HTTP) without reactive WebFlux complexity. |
| **PostgreSQL 17 + Flyway (`ddl-auto: validate`)** | ACID transactions, partial unique indexes, `LOWER()` functional indexes, and full-text search out-of-the-box; Flyway guarantees reproducible schema migrations vs `ddl-auto=update`. |
| **Stateless JWT (15 min) + Opaque Rotating Refresh Token (`HttpOnly` Cookie, SHA-256 hashed)** | Avoids `localStorage` XSS token theft; short-lived JWTs scale horizontally without DB lookups per request, while hashed refresh tokens with `family_id` enable instant reuse detection and revocation. |
| **Caffeine (`RateLimiter` interface)** | Zero-latency in-process bounded cache for single-instance rate limiting now, behind a `RateLimiter` interface that swaps cleanly to Redis in Phase 11. |
| **RFC 9457 `ProblemDetail`** | Standardized, machine-readable error responses natively supported by Spring Boot 4 (`spring.mvc.problemdetails.enabled=true`). |
| **MapStruct + Java `record` DTOs** | Compile-time generated mappers with zero reflection overhead and immutable DTOs. |
| **Testcontainers (`postgres:17-alpine`)** | Tests run against real PostgreSQL 17 (verifying Flyway SQL, `LOWER()` unique indexes, and constraints) instead of H2 dialect approximations. |
## Phase 6 classroom and completion

Use the booking UUID as the literal room key inside the JaaS application. Issue a token for up to five minutes, bounded by lesson end, with tutor-only moderation. Allow admission from the scheduled start. Let the booked tutor explicitly mark the lesson complete after it ends, since a local browser disconnect cannot establish attendance. Reuse the booking record and payment ledger, so this phase needs no schema change.
