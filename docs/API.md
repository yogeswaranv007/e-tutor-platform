# E-Tutor API Reference

Base URL: `/api/v1`

## Phase 1: Authentication & Users

### `POST /api/v1/auth/register` (Public, Rate Limited)
Registers a `STUDENT` or `TUTOR` (`ADMIN` is rejected with `400`).
- **Request**: `{ "email": "alice@example.com", "username": "alice_01", "password": "Password123!", "role": "STUDENT" }`
- **Response (`201 Created`)**: `{ "accessToken": "...", "tokenType": "Bearer", "expiresInSeconds": 900, "user": { "id": "...", "email": "...", "username": "alice_01", "role": "STUDENT", "createdAt": "..." } }` + `Set-Cookie: refresh_token=...; HttpOnly; SameSite=Lax; Path=/api/v1/auth`
- **Errors**: `400` (validation / `ADMIN` role), `409` (email or username already exists, case-insensitive), `429` (rate limit)

### `POST /api/v1/auth/login` (Public, Rate Limited)
Authenticates by email or username (case-insensitive) + password.
- **Request**: `{ "identifier": "alice_01", "password": "Password123!" }`
- **Response (`200 OK`)**: `AuthResponse` + `Set-Cookie: refresh_token=...`
- **Errors**: `401` (bad credentials), `429` (rate limit)

### `POST /api/v1/auth/refresh` (Public via `refresh_token` Cookie, Rate Limited)
Rotates the refresh token in the same `family_id`. If a previously revoked token is reused, revokes the entire token family.
- **Response (`200 OK`)**: New `AuthResponse` + rotated `Set-Cookie: refresh_token=...`
- **Errors**: `401` (missing, invalid, expired, or reused token)

### `POST /api/v1/auth/logout` (Public via `refresh_token` Cookie)
Revokes the token family and clears the `refresh_token` cookie (`Max-Age=0`).
- **Response (`204 No Content`)**

### `GET /api/v1/users/me` (Authenticated — `Bearer <accessToken>`)
Returns the current user derived from `SecurityContext`.
- **Response (`200 OK`)**: `UserResponse`
- **Errors**: `401` (missing/invalid JWT)
