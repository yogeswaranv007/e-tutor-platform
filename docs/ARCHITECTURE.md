# E-Tutor Architecture

## Backend (`backend/`)
- **Pattern**: Modular monolith, package-by-feature under `com.etutor`:
  - `com.etutor.common`: `AppProperties`, `OpenApiConfig`, RFC 9457 `GlobalExceptionHandler`, `RateLimiter` (`CaffeineRateLimiter`)
  - `com.etutor.user`: `User`, `Role`, `UserRepository`, `UserMapper`, `UserService`, `UserController`
  - `com.etutor.auth`: `RefreshToken`, `RefreshTokenRepository`, `AuthService`, `AuthController`, `security/*` (`JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `SecurityConfig`)
- **Layering**: `Controller -> Service -> Repository`. Entities never leave the service layer; `record` DTOs + MapStruct are used at boundaries.
- **Database**: PostgreSQL 17 + Flyway (`V1__init_schema.sql`), `ddl-auto: validate`, `open-in-view: false`, virtual threads enabled.
- **Security**: Stateless Spring Security (`SessionCreationPolicy.STATELESS`), BCrypt (cost 12), 15-min HS256 JWT access tokens, opaque `HttpOnly` `SameSite=Lax` refresh token cookie stored as SHA-256 hash in `refresh_tokens` with family-wide reuse detection.

## Frontend (`frontend/`)
- To be scaffolded in Phase 1 frontend (`React 19 + TypeScript + Vite + Tailwind CSS v4`). See [SCREENS.md](design/SCREENS.md) and [TOKENS.md](design/TOKENS.md).
