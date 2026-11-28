# E-Tutor API Reference

Base URL: `/api/v1`

## Phase 5 — Razorpay payments and refund review

| Method and path | Access | Purpose |
|---|---|---|
| `POST /payments/orders` | Student owner | Create or reuse an order from `{ bookingId }`. Returns the public key, order ID, stored price and INR. |
| `POST /payments/verify` | Student owner | Verify `{ orderId, paymentId, signature }` against the stored order and fetch provider status. |
| `GET /payments` | Student or tutor | Own transaction history with attempts and refunds. Accepts `bookingId` and zero-based `page`. |
| `POST /payments/bookings/{id}/refund-requests` | Student owner | Request review of a cancelled paid booking. Requires UUID `Idempotency-Key` and `{ reason }`. |
| `GET /payments/refunds/requests` | Admin | List requests awaiting review. |
| `POST /payments/refunds/{id}/approve` | Admin | Approve full or partial `{ amountPaise }` within the remaining balance. |
| `POST /webhooks/razorpay` | Razorpay HMAC | Verify raw bytes and process declared event. Requires event ID and signature headers. |

An order initially awaits payment. Individual attempts become `AUTHORIZED`, `FAILED` or `CAPTURED`. A confirmed booking requires a verified capture for the exact amount while the hold is active. Captured payments that cannot be applied queue a full refund. A cancelled paid booking can be submitted for review. Approval is required before those refunds are sent. Refund rows progress through `REQUESTED`, `QUEUED`, `PENDING`, and then `PROCESSED` or `FAILED`. Partial and full refund totals derive from processed rows.

Webhook processing and event deduplication commit together. Recoverable failures can be retried because the event insert rolls back. The refund worker retries with the same provider key and payload. Setup and recovery steps are in [Razorpay setup](RAZORPAY_SETUP.md).

## Phase 4 — Booking holds

| Method and path | Access | Response |
|---|---|---|
| `POST /bookings` | Student | `201` and Location header for a new hold, or `200` for a matching retry |
| `GET /bookings` | Student or tutor | Own records in `{ bookings, total, page, size }` |
| `GET /bookings/{id}` | Booking participant | Booking details and effective status |
| `POST /bookings/{id}/cancel` | Booking participant | Updated booking |

Create with a UUID `Idempotency-Key` header and JSON containing `tutorId`, `subjectId`, `start` (ISO instant), `durationMinutes`, and `pricePaise`. Duration and price represent the reviewed quote. The backend rechecks both against the tutor's latest schedule and rate, and rounds the prorated session price to the nearest paise, half up. It derives the student from the bearer token. Matching retries return the original record even if the hold expired. Changing the payload under the same key, requesting an unavailable slot, or using a stale quote returns `409`. New attempts are limited to 20 per minute per student per instance. Unrelated booking IDs return `404`.

List parameters are `history` (default false), `page` (zero-based), and `size` (1–50, default 12). Upcoming includes future pending and confirmed bookings. History includes past sessions and cancelled or expired holds. Responses include immutable session, price and name snapshots, expiry, and relevant transition timestamps.

Published availability allows an immediate unpaid hold. There is no separate tutor approval. Either participant can cancel a pending or confirmed session before its start. Terminal states are `CANCELLED`, `EXPIRED`, and `COMPLETED`. Trusted transition methods allow verification of the exact payment amount before expiry and completion after a confirmed session ends. These methods have no public endpoint. Phase 5 must verify and deduplicate provider events before calling them and handle late captures outside the booking state machine.

`BOOKING_HOLD_MINUTES` defaults to 10 (supported range 1–60). Holds cannot outlast the session start. Reads ignore elapsed holds immediately, and creation releases relevant elapsed rows before inserting. The scheduled worker runs every `BOOKING_EXPIRY_SCAN_MS` (default 30,000) locally and on each production replica, claims bounded PostgreSQL batches with `SKIP LOCKED`, and resumes after restart.

## Phase 3 — Availability and tutor discovery

| Method and path | Access | Response |
|---|---|---|
| `GET /tutor/availability` | Tutor, own schedule | Schedule or default settings |
| `PUT /tutor/availability` | Tutor, own schedule | Saved schedule with incremented revision |
| `GET /tutors` | Public | `{ tutors, nextCursor }` |
| `GET /tutors/{id}` | Public | Tutor card, bio, qualifications, expertise and timezone |
| `GET /tutors/{id}/slots` | Public | `{ timezone, durationMinutes, from, slots: [{ start, end }] }` |

Tutor IDs are user UUIDs. Discovery includes enabled tutor accounts with a saved profile. It returns public profile fields. Search accepts `q`, `subject` (UUID), `language`, `minPrice` and `maxPrice` (paise per hour), `minExperience`, `sort` (`NAME`, `PRICE_ASC`, `PRICE_DESC`, `EXPERIENCE`), `limit` (1–48, default 12), and `cursor`. Pass the returned cursor with the same filters and sort.

Schedule PUT replaces the schedule as one transaction. Start from GET, keep its revision and timezone, and submit the edited payload:

```json
{
  "timezone": "Asia/Kolkata",
  "revision": 0,
  "durationMinutes": 30,
  "bufferMinutes": 10,
  "weekly": [{ "weekday": 1, "windows": [{ "startMinute": 540, "endMinute": 720 }] }],
  "exceptions": [{ "date": "2026-12-07", "windows": [] }]
}
```

Weekdays use ISO numbering from Monday (1) to Sunday (7). Windows are half-open local minute ranges. End minute 1440 is midnight. Split overnight availability across two dates. Exceptions replace weekly hours on their date, and an empty exception closes that day. Each day supports up to 12 windows. An invalid range, duplicate date, overlap, or malformed parameter returns `400`. A stale revision or timezone returns `409`.

Slots accept `from` (ISO date in the tutor’s timezone) and `days` (1–14, default 7). Omit `from` to start today. Results use UTC instants and exclude elapsed slots, closures, missing local times, and slots that span offset transitions. Repeated local times can yield two distinct UTC instants. The service checks active booking intervals, including buffer time. Creating a reservation recalculates availability under the tutor's schedule lock.

## Phase 2: Profiles, Subjects & Photos

| Method | Endpoint | Authorization | Purpose |
|---|---|---|---|
| `GET` | `/subjects` | Public | List active subjects in name order |
| `GET` | `/profiles/student/me` | `STUDENT` | Read the caller's student profile |
| `PUT` | `/profiles/student/me` | `STUDENT` | Create or replace the caller's student profile |
| `GET` | `/profiles/tutor/me` | `TUTOR` | Read the caller's tutor profile |
| `PUT` | `/profiles/tutor/me` | `TUTOR` | Create or replace the caller's tutor profile |
| `POST` | `/profiles/me/avatar` | `STUDENT`, `TUTOR` | Upload or replace the caller's photo. Returns `204`. |
| `GET` | `/profiles/me/avatar` | `STUDENT`, `TUTOR` | Read the caller's PNG with `Cache-Control: no-store`. |

Tutor rates are stored and transported as integer paise. Profile timezones must be valid IANA zone IDs. Subject IDs must refer to active catalogue entries. A missing profile returns `404`; cross-role access returns `403`.

Student PUT fields are `fullName`, `timezone`, `preferredSubjectIds`, and optional `academicLevel`, `learningInterests`, and `learningPreferences`. Tutor PUT fields are `fullName`, `timezone`, `professionalBio`, `qualifications`, `yearsExperience`, `languages`, `hourlyRatePaise`, `subjectIds`, and optional `areasOfExpertise`. Read responses include resolved subjects and an optional authenticated `avatarUrl`. Read the account email from `/users/me`.

Upload a JPEG or PNG as multipart field `file` after saving the profile. Uploads are limited to 5 MiB and 4096 pixels per side. The server decodes and re-encodes images as PNGs up to 512 pixels per side. Invalid images return `400`, missing profiles or photos return `404`, and multipart size violations return `413`. The caller is identified by the bearer token.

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
# Phase 6 dashboards and classrooms

| Method and path | Access and result |
|---|---|
| `GET /api/v1/dashboard/student` | Student only. Returns `serverTime`, up to five `scheduled` bookings and five `recent` bookings owned by the student. |
| `GET /api/v1/dashboard/tutor` | Tutor only. Returns the tutor's `schedule` with the same structure and `completedNetPaise`, the sum of applied captures on completed lessons less processed refunds. |
| `POST /api/v1/sessions/{bookingId}/join` | The booked student or tutor with an active account. During a confirmed lesson, returns `appId`, `roomName`, `jwt` and `expiresAt` with `Cache-Control: no-store`. Tokens expire in at most five minutes and by lesson end. |
| `POST /api/v1/sessions/{bookingId}/complete` | The booked tutor only. Marks an ended confirmed booking completed and returns the booking. Repeating the request returns the original completion timestamp. |

Scheduled includes active holds and confirmed lessons whose end is in the future. Recent includes other bookings, newest scheduled start first. Booking and cancellation actions use the existing booking APIs. Classroom calls return 401 for missing authentication, 403 for forbidden roles or disabled accounts, 404 for missing or other participants' bookings, 409 for ineligible status or timing, and 503 for an eligible join with unavailable video configuration.
