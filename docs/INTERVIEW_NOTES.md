# Interview Notes

## Phase 1: Auth, JWT & Security

### Key Concepts
1. **Access Token (in memory) + Refresh Token (`HttpOnly` Cookie)**:
   - Access tokens are short-lived (15 min) and kept only in JS memory so XSS cannot exfiltrate persistent credentials.
   - Refresh tokens are sent only on `/api/v1/auth` via `HttpOnly`, `SameSite=Lax`, `Secure` (in prod) cookies, and stored **SHA-256 hashed** in `refresh_tokens` so a DB leak does not expose usable tokens.
2. **Refresh Token Rotation & Reuse Detection**:
   - Every `/refresh` revokes the old token and issues a new one in the same `family_id`.
   - If a stolen/already-revoked token is replayed, the server detects `revoked == true` and revokes the **entire `family_id`** (`@Transactional(noRollbackFor = UnauthorizedException.class)` so the revocation persists even though `UnauthorizedException` is thrown!).
3. **Case-Insensitive Uniqueness**:
   - `uq_users_email_lower` and `uq_users_username_lower` (`LOWER(email)`, `LOWER(username)`) prevent `Alice@example.com` and `alice@example.com` from both registering even under concurrent requests.
4. **`HandlerExceptionResolver` in Spring Security**:
   - Delegating `authenticationEntryPoint` and `accessDeniedHandler` to `HandlerExceptionResolver` ensures `401`/`403` security errors flow through `@RestControllerAdvice` and return consistent RFC 9457 `ProblemDetail` payloads.

### Likely Interview Questions
- *Why store refresh tokens hashed in the DB instead of plaintext?* (Same reason as passwords: DB read compromise cannot be used to mint sessions; SHA-256 is fast and safe here because the raw token has 384 bits of `SecureRandom` entropy.)
- *Why `noRollbackFor = UnauthorizedException.class` on `refresh()`?* (In Spring `@Transactional`, runtime exceptions roll back by default; if reuse is detected, rolling back would undo `revokeAllByFamilyId`!)
- *Why `open-in-view: false`?* (Prevents lazy-loading queries during JSON serialization in controllers, avoiding hidden N+1 queries and holding DB connections during network I/O.)
## Phase 6 classroom access

Booking confirmation, ownership, the session window and the current account state are checked server-side before a JaaS credential is issued. The token binds the user and exact room and carries only participant display information. We verify RS256 signatures and authorization with generated credentials in PostgreSQL integration tests. Media transport requires a separate two-participant test against the configured JaaS application.
