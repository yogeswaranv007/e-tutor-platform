# E-Tutor — Database & API Documentation

## 1. Database Design (PostgreSQL 17 + Flyway)

- **Configuration:** `spring.jpa.hibernate.ddl-auto: validate`, `spring.jpa.open-in-view: false`, `spring.flyway.baseline-on-migrate: false`.
- **Current Migration:** [V1__init_schema.sql](file:///d:/project/etutor-spring/backend/src/main/resources/db/migration/V1__init_schema.sql)

### Existing Tables (`V1`)

```mermaid
erDiagram
    users ||--o{ refresh_tokens : "has"
    users {
        uuid id PK
        varchar email "uq_users_email_lower"
        varchar username "uq_users_username_lower"
        varchar password_hash
        varchar role "STUDENT | TUTOR | ADMIN"
        boolean enabled
        timestamptz created_at
        timestamptz updated_at
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK "SHA-256 hex"
        uuid family_id
        timestamptz expires_at
        boolean revoked
        timestamptz created_at
    }
```

- **Constraints & Indexes in `V1`:**
  - `users`: `CHECK (role IN ('STUDENT', 'TUTOR', 'ADMIN'))`, `uq_users_email_lower` on `LOWER(email)`, `uq_users_username_lower` on `LOWER(username)`.
  - `refresh_tokens`: `user_id REFERENCES users(id) ON DELETE CASCADE`, `token_hash UNIQUE`, `idx_refresh_tokens_user_id`, `idx_refresh_tokens_family_id`.

### Schema Additions
- `V2`: `student_profiles`, `tutor_profiles`, `subjects`, `tutor_subjects`
- `V2.1`: `profile_avatars`
- `V3`: normalized tutor schedule settings, days and windows, plus indexed tutor search
- `V4`: `bookings` with instant intervals, durable expiry, quote and name snapshots, cancellation audit and per-student idempotency. PostgreSQL exclusion constraints protect active tutor and student ranges.
- `V5`: `payment_orders`, `payment_attempts`, `payment_webhook_events`, and `payment_refunds`. Orders are unique per booking, provider IDs are unique, and at most one captured attempt is applied per order. Webhook IDs and digests are persisted without storing raw payloads.
- Phase 6 uses existing participant booking indexes, booking status and `completed_at`, plus the verified capture and refund ledger. Room identifiers derive from booking UUIDs. Private keys and admission tokens are kept outside PostgreSQL. Phase 6 has no schema migration.
- `V6`/`V7`: `assignments`, `submissions`
- `V8`: `conversations`, `messages`
- `V9`: `subscription_plans`, `subscriptions`, `reviews` (unique `booking_id`)

---

## 2. Existing API Endpoints (Implemented & Verified in Phase 1)

| Method | Path | Controller | Auth | Request / Response | Service & Repo |
|---|---|---|---|---|---|
| `POST` | `/api/v1/auth/register` | `AuthController` | Public (20 req/min/IP) | Body: `{email, username, password, role}` -> `201 AuthResponse` + `Set-Cookie: refresh_token` | `AuthService`, `UserRepository`, `RefreshTokenRepository` |
| `POST` | `/api/v1/auth/login` | `AuthController` | Public (20 req/min/IP) | Body: `{identifier, password}` -> `200 AuthResponse` + `Set-Cookie: refresh_token` | `AuthService`, `AuthenticationManager`, `UserRepository` |
| `POST` | `/api/v1/auth/refresh` | `AuthController` | Cookie `refresh_token` (20 req/min/IP) | Cookie -> `200 AuthResponse` + rotated `Set-Cookie` (or `401` + family revocation on reuse) | `AuthService`, `RefreshTokenRepository` |
| `POST` | `/api/v1/auth/logout` | `AuthController` | Cookie `refresh_token` | Cookie -> `204 No Content` + `Max-Age=0` cookie | `AuthService`, `RefreshTokenRepository` |
| `GET` | `/api/v1/users/me` | `UserController` | Bearer JWT (`AUTHENTICATED`) | Header `Authorization: Bearer ...` -> `200 UserResponse` | `UserService`, `UserRepository` |
| `GET` | `/actuator/health` | Spring Actuator | Public | `{"status":"UP"}` | Spring Boot Actuator |

---

## 3. Planned Missing APIs (Phases 2–9)
- **Phase 2:** `/api/v1/profiles/student/me`, `/api/v1/profiles/tutor/me`, `/api/v1/profiles/me/avatar`, `/api/v1/subjects`
- **Phase 3:** `/api/v1/tutors` (keyset-paginated search), `/api/v1/tutors/{id}`, `/api/v1/tutor/availability`
- **Phase 4 (implemented):** booking hold, list, detail and cancellation. See [API reference](docs/API.md).
- **Phase 5:** Order, verification, webhook, transaction history and refund review endpoints. See [API reference](docs/API.md).
- **Phase 6 (implemented):** `GET /api/v1/dashboard/student`, `GET /api/v1/dashboard/tutor`, `POST /api/v1/sessions/{bookingId}/join`, and `POST /api/v1/sessions/{bookingId}/complete`. See [API reference](docs/API.md).
- **Phase 7:** `/api/v1/assignments/**`, `/api/v1/submissions/**`
- **Phase 8:** `/api/v1/conversations/**` + STOMP `/ws` (`/app/chat.send`, `/user/queue/messages`)
- **Phase 9:** `/api/v1/plans/**`, `/api/v1/subscriptions/**`, `/api/v1/reviews/**`, `/api/v1/admin/**`
