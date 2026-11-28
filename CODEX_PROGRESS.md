# E-Tutor Development Progress

## Phase 6 dashboards and classrooms implemented, live JaaS verification pending

- Student and tutor dashboards now show upcoming and in-progress lessons, active holds and recent bookings from PostgreSQL. Tutors also see completed-session collections after processed refunds, calculated by the same query as the transaction ledger.
- Booked participants enter from the dashboard or booking details. The join API checks the current account, participant ownership, verified booking confirmation and the scheduled window before issuing a room-specific RS256 token. The tutor is the moderator. The room opens at the scheduled start, and admission tokens expire within five minutes or by lesson end. The booked tutor can mark an ended lesson complete from booking details.
- API additions are `GET /api/v1/dashboard/student`, `GET /api/v1/dashboard/tutor`, `POST /api/v1/sessions/{bookingId}/join` and `POST /api/v1/sessions/{bookingId}/complete`. Existing booking and payment tables already hold the needed data. Flyway ran against a fresh PostgreSQL 17 database with the existing migrations.
- Full clean-source `mvn -B verify` passed 38 tests without failures, errors or skips. The four added tests cover authenticated ownership and roles, RS256 claims and signature, join timing and booking state, missing provider configuration, tutor-only completion and matching net collections. Frontend typecheck, lint, all seven tests and production build passed. The initial JavaScript bundle was 129.25 kB gzipped.
- Edge smoke used the real frontend, Spring Boot APIs and an isolated PostgreSQL database. It verified student at 1440 px and tutor at 390 px, dashboard rows, active and future classroom states, entry and leave, refusal for an unrelated account, tutor completion persisted after navigation and ₹20.00 shown in collections. The browser intercepted the JaaS SDK with a local iframe fixture. Live two-way audio/video and provider-side moderator behavior remain pending.
- Configure the JaaS app in the [setup guide](docs/JAAS_SETUP.md), then run the two-participant media check before marking Phase 6 fully verified.

## Phase 5 complete at the implementation and application verification level

The project owner accepted the outstanding Razorpay delivery-history limitation for the Phase 6 transition on 2026-11-29. The retained backend reports show 34 tests passed, with zero failures, errors or skips. Sandbox evidence covers order creation and payment verification, successful and failed attempts, booking expiry and late capture, one full refund, signed payment and refund events, refund completion in PostgreSQL and the released slot. Automated tests also verify invalid-signature rejection and idempotency by event ID and payload digest.

Razorpay's actual delivery attempt history for `U5fUqEnxoTuUmI` remains unverified. The PostgreSQL integration test verifies application-level retries and idempotency. The following entries preserve the earlier investigation and its status at the time.

### Final provider retry gate

- PostgreSQL confirms accepted `refund.processed` event `U5fUqEnxoTuUmI` at 2026-11-28 16:53:53.974 UTC and one `PROCESSED` refund `rfnd_U5fUCcu9dO8UiV`. The deduplicated row cannot establish the provider's attempt count, attempt timestamps, HTTP codes, or first-attempt outcome.
- No documented delivery-history API was found for the configured Payments Test Mode keys. Razorpay documents access via [Dashboard delivery history](https://razorpay.com/blog/payment-gateway-webhooks-india/) for authorized Owner, Pseudo Owner, or R&D roles, with a three-hour log view. Inspect **Test Mode → Developers → Webhooks → configured endpoint → delivery history** and match `x-razorpay-event-id` to `U5fUqEnxoTuUmI`. Record only attempt timestamp, HTTP code, and outcome. If history has aged out, an authorized operator can ask Razorpay Support whether it can retrieve the historical attempts. An acknowledged event is ineligible for self-service replay.
- Added an isolated PostgreSQL Testcontainers test that verifies HMAC using the production verifier and test-only signing material. It models a valid delivery failing before its refund row exists, followed by a successful retry, repeated event ID, and identical raw body under a different event ID. This is local test evidence, separate from actual Razorpay delivery history. Phase 5 remains open and Phase 6 has not started.
- Full `mvn -B verify` passed 34 tests with zero failures, errors, or skips. In the new test the initial delivery returned HTTP 409 and rolled back, a changed body with the original signature returned 401, and the successful retry and both duplicates returned 204. The refund was processed once, its PostgreSQL row version stayed unchanged on duplicates, the booking stayed expired, and no extra provider refund call was made.

- Reconciled booking `1103a4ce-bfe0-4b57-9dce-766f37cf3364` and Razorpay Test Mode order `order_U5fIh9Uu5dfHTv`. The order was paid for ₹20.00 INR with one attempt. Payment `pay_U5fIsdOrRmdh8W` has `captured=true` and is now fully refunded. The booking expired at 16:52:10.419 UTC on 2026-11-28, remains `EXPIRED`, and has no confirmation timestamp. The local capture was recorded at 16:53:12.328 UTC with `applied=false`, about 62 seconds after expiry. Razorpay's payment response supplies a creation time of 16:42:35 UTC and no exact capture timestamp. The signed capture delivery proves post-expiry handling, while the operator's account places the actual mock success after expiry.
- Razorpay and PostgreSQL both show exactly one full ₹20.00 refund, `rfnd_U5fUCcu9dO8UiV`, for this payment. Provider status is `processed` and the local row is `PROCESSED`. Provider creation was 16:53:18 UTC, and the provider receipt matches local refund UUID `afa2d533-227c-4f4b-bdff-b2523b262751`. That UUID is also the refund idempotency key used by the service. No manual record changes or refund requests were made.
- Signed events persisted: `U5fU5UDqb5xcgX` authorized at 16:53:11.853 UTC, `U5fU6IVciKnvMM` captured at 16:53:12.328 UTC, `U5fUlxtiuSIy5p` refund created at 16:53:50.173 UTC, and `U5fUqEnxoTuUmI` refund processed at 16:53:53.974 UTC. The reported UI showed an earlier processing snapshot. The slot on 2026-11-29 from 10:00 to 10:30 UTC still appears in the slots API and PostgreSQL showed zero active overlaps.
- Genuine capture handling after expiry, one full refund and signed refund delivery are verified. A genuine provider retry remains unverified. A single persisted row per event does not establish delivery-attempt count. Phase 5 remains open and Phase 6 stays on hold.
- All 13 targeted booking, payment, and signature tests passed. The automated cases include late capture, duplicate handling, refund retries and state updates, and booking expiry.

- Reconciled Razorpay Test Mode order `order_U5emprwjsKfU0A` with booking `e562c03e-4748-490b-a482-6773164d2032`. Razorpay reports three ₹20 Netbanking attempts: `pay_U5en4U4wvI0O7i` and `pay_U5eooVfFITEvQM` failed, and `pay_U5epsS3WW2Ioz6` was captured. PostgreSQL matches all three IDs and statuses. Only the capture was applied and no refund rows exist for any of these attempts. Razorpay reports zero refunded paise for all three.
- PostgreSQL accepted signed failure events `U5enABxpFqEfHG` and `U5eosf0skwHffT`, followed by authorization `U5epwmh3yGlRwh` and capture `U5epxczURPe6Wp`. The booking was confirmed at 16:15:12 UTC, before both its 16:22:08 UTC deadline and the later browser verification response. The database has one applied capture and one confirmation timestamp. It enforces unique webhook IDs and body digests and at most one applied payment per order. Persisted events do not establish whether Razorpay retried delivery.
- Real failure-webhook and successful-retry checks are verified. A fresh order is required for the late-capture test. Late-capture refund, signed refund webhook and provider retry evidence remain outstanding. Phase 6 stays on hold.
- Both targeted PostgreSQL duplicate-capture tests passed with a mocked provider. These cover re-delivery of the same capture, identical capture payload under another event ID, and one queued refund for a distinct second capture. They are separate from provider delivery retry verification.

- Added an opt-in development checkout report at `?checkoutDebug=1`. The read-only report can be copied or cleared and reopens in the same browser profile and student account. It shows up to 100 events from the last 24 hours with UTC timestamps, allowlisted event labels, order IDs, and an allowlisted backend verification outcome when available. It excludes payment IDs, signatures, credentials, contact details, and provider payloads. When browser storage is blocked, the report is available for the current tab.
- All five frontend diagnostics tests passed, along with typecheck, lint and the production build. An Edge fixture at 390 px verified default-off behavior, failure/dismissal and verification events, persistence after closing and reopening the tab, clipboard export and clearing. Payment logic was unchanged. Actual sandbox failure, late capture, signed refund delivery and provider retries remain unverified. Phase 6 remains on hold.

- Reconciled the latest reported browser runs through PostgreSQL and the configured Razorpay Test Mode API. There are still nine local orders and one provider payment. The newest order remains `order_U5cMvJKPy3vJbT`, with zero attempts. Each of the other seven unpaid orders also has zero attempts. The sole provider payment, `pay_U5ZLvVbON2g6LF`, remains captured for ₹20.00 against the previously confirmed booking and has no provider refund. PostgreSQL still has one applied capture, two signed events for the earlier checkout, and no refund rows. The public webhook endpoint returned HTTP 401 to an invalid-signature probe.
- Checkout tracing is opt-in and browser-console only. No console capture from the reported runs was available to inspect. Failed Netbanking, late capture, signed refund delivery, and provider retry/duplicate delivery remain unverified. Phase 6 stays on hold.

### Direct order reconciliation (2026-11-28)

Razorpay returned all nine database order IDs using the configured Test Mode credentials. Every receipt matched its E-Tutor booking UUID. All nine orders matched the local ₹20.00 (2,000 paise) price and INR currency. The table records the PostgreSQL order creation time in IST and the booking status at query time. The payment-attempt primary key is the Razorpay payment ID.

| E-Tutor booking | Razorpay order | Local payment record | Booking | Created IST | Provider order / attempts |
|---|---|---|---|---|---|
| `a379778c-d89f-4c91-8502-d262f2c6286c` | `order_U5cMvJKPy3vJbT` | — | PENDING_PAYMENT | 19:20:18 | created / 0 |
| `0850ebe2-18aa-4a1e-af8f-779dc0316c17` | `order_U5cMOOxtoAIB8M` | — | PENDING_PAYMENT | 19:19:48 | created / 0 |
| `ff34cb58-a2b4-43df-9398-2e6ddc374cec` | `order_U5cLAsc6d9oNOw` | — | PENDING_PAYMENT | 19:18:39 | created / 0 |
| `7f1941fc-63fd-46f8-98ca-81430a6a5fca` | `order_U5cKOCj9jPAr0p` | — | PENDING_PAYMENT | 19:17:54 | created / 0 |
| `ac90ff29-2d3f-4af0-9585-40c55ab1ac0c` | `order_U5cBRTxMtG8DF7` | — | EXPIRED | 19:09:26 | created / 0 |
| `fab9bbd3-2abc-4fae-8002-3a12e3873b99` | `order_U5ZUUsd0hUsaO4` | — | EXPIRED | 16:31:24 | created / 0 |
| `9fa952e3-9fc6-4e3e-b705-ab16e3244f60` | `order_U5ZKR5EBO0HaEq` | `pay_U5ZLvVbON2g6LF` (CAPTURED) | CONFIRMED | 16:21:52 | paid / 1 |
| `09d23502-a731-45d5-9e11-e8f7d2e76c06` | `order_U5YzsN7MLyeXGu` | — | EXPIRED | 16:02:24 | created / 0 |
| `feb66acc-cd3f-4e01-b896-ae3ccff260e2` | `order_U5Yy57QcInm4sq` | — | EXPIRED | 16:00:42 | created / 0 |

The sole provider payment was captured for ₹20.00 and had zero refunds. The eight other orders returned empty payment lists and therefore have no captured amount or refund. The prior browser reproduction observed HTTP 200 for the E-Tutor order endpoint and Checkout SDK, a matching order ID, no uncaught page error or verification request in the instrumented launch, and the hosted contact prompt in a separate run. This establishes a pre-submission reproduction, but historical contact submission, payment-method selection, and modal actions cannot be reconstructed from zero-attempt records.

Added opt-in dev-only lifecycle tracing with `?checkoutDebug=1` on the checkout page. It logs an event label and order ID. Browser fixtures verified the trace is disabled by default and excludes sample signature and payment ID fields. Failed payment, late capture, refund delivery and provider retry evidence are still required before Phase 6.

- Rechecked the reported failed and late-successful checkouts. The supplied report still contained placeholders. Reconciled nine local orders and their provider payment lists against the configured Razorpay Test Mode account. Eight orders showed zero attempts and no payments. The earlier ₹20 capture remains the only provider payment returned and has no provider refund. PostgreSQL still shows only the earlier authorized and captured events and no refund rows. The public webhook route still rejects an invalid signature with HTTP 401. No matching failed payment, late capture, signed refund event, or retry can be substantiated from these records. Phase 6 stays on hold.

- Zero-attempt diagnosis reproduced in Edge. The order endpoint and Razorpay Checkout script returned HTTP 200, returned order IDs matched the ledger, and the instrumented launch showed no page errors or verification requests. A separate fresh run visibly reached the hosted Test Mode contact screen and stopped before submitting a mobile number or selecting a payment method. Razorpay then returned `created`, zero attempts, and zero payments for `order_U5cMvJKPy3vJbT`. This confirms how an opened but unsubmitted checkout produces a zero-attempt order. It does not establish the exact last interaction for each historical order. The previous genuine capture still proves the server can receive and apply signed payment events.
- Fixed a frontend issue where modal dismissal could overwrite failure feedback. Checkout now preserves that feedback and explicitly distinguishes unapplied captures from confirmed bookings while showing refund status. Edge fixture checks passed at 390 px and 1440 px for dismissal, failure followed by dismissal, expiry, late capture, pending and processed refunds, and confirmation. These checks had no horizontal overflow. Full backend verification passed all 33 tests, and frontend typecheck, lint and build passed.
- The existing tunnel rejected an invalid test signature with HTTP 401. The remaining live sandbox step requires the authorized operator to complete Razorpay's contact prompt and select mock outcomes in two fresh orders. Provider-generated failed payment, late capture, refund delivery and retry evidence remain pending. Phase 6 has not started.

- Reconciled all five persisted checkout orders against the configured Razorpay Test Mode account. The earlier ₹20 capture remains the only payment returned by the provider. Its refund list is empty. The other four orders are `created` with zero attempts. PostgreSQL contains only the earlier signed `payment.authorized` and `payment.captured` events and no refund record. The public webhook route still rejects invalid signatures with HTTP 401. The reported failed and late checkouts could not be matched to provider or local records. Obtain their exact order and payment IDs from Test Mode and inspect the corresponding delivery history. Provider retry and refund verification remain open. On this recheck, all 33 backend tests and frontend typecheck, lint and production build passed.

- Sandbox recheck reached the actual Razorpay-hosted Test Mode checkout for a fresh ₹20 order. The hosted screen required a mobile number before showing payment methods, so no contact data or payment outcome was submitted in that run. The existing tunnel still reached the real `POST /api/v1/webhooks/razorpay` endpoint and an invalid signature was rejected with HTTP 401.
- Edge responsive checks passed at 390 px and 1440 px. With isolated browser fixtures, a failed attempt, expired booking, pending refund and completed refund each rendered with explicit text and no horizontal overflow. These are UI checks. Provider-generated failure, late-capture and refund deliveries remain outstanding.
- Re-ran `mvn -B verify` with PostgreSQL Testcontainers. All 33 tests passed with no failures, errors or skips. Frontend typecheck, lint and production build also passed. Phase 6 remains gated on the outstanding sandbox evidence.

- Expanded automated payment coverage for a second distinct capture on one booking, an incorrect captured amount, malformed or oversized webhook bodies, event ID reuse with a different payload, unauthorized refund requests, and approvals above the captured amount. Full `mvn -B verify` passed 33 tests with zero failures, errors, or skips. These checks use PostgreSQL Testcontainers and a mocked provider.

- A genuine Razorpay Test Mode checkout on 2026-11-28 captured ₹20.00 and confirmed booking `9fa952e3-9fc6-4e3e-b705-ab16e3244f60` at 16:23:28 IST. PostgreSQL recorded the matching payment as `CAPTURED` and applied to the booking, and stored both signed `payment.authorized` and `payment.captured` events. Sandbox duplicate delivery, failed checkout, late capture and refund verification are still pending.
- Read-only reconciliation with the Razorpay Test Mode API confirmed the paid order and matching captured payment for ₹20.00. The booking has one applied attempt and no refund. Razorpay Dashboard self-service replay excludes acknowledged events, so provider replay of this accepted capture has not been verified. Use a separate sandbox booking for failed checkout and late-capture refund verification.

- A real Razorpay Test Mode order for ₹20.00 succeeded after loading the updated backend configuration. A retry reused the same order, student history returned one transaction, and the unpaid booking stayed pending. Fixed the student refund-history SQL separator and added regression coverage for an owned order with no refunds. Public routing still rejects an invalid signature. Provider checkout capture and authentic webhook delivery remain pending.

- Verified the temporary zrok public route on 2026-11-28. The Spring webhook returned `401 Invalid payment signature` for an intentionally invalid signature, and the webhook-only relay returned `404` for the health endpoint. Razorpay Dashboard setup and an authentic Test Mode delivery are pending.

- Added `V5__razorpay_payments.sql` for orders, provider attempts, signed webhook event digests, and refund records. The backend creates one order per booking using the stored price and verifies captures against the provider. An unapplicable capture queues a full refund, and cancelled paid bookings can enter admin refund review for full or partial approval.
- Added student checkout, payment history and transaction/refund detail, tutor completed-session collections and transactions, and responsive dashboard action cards. Tutor payouts remain outside this phase. Provider-console refunds created outside E-Tutor require manual reconciliation.
- Local browser smoke passed with real Spring and disposable PostgreSQL, using the provider-disabled configuration. A student at 390 px reviewed a hold, saw the checkout configuration error, and opened history. A tutor at 1280 px opened earnings, their unpaid booking, and transaction details. No provider payment was made.
- Frontend typecheck, lint and build passed. Initial bundle is 129.12 kB gzip.
- `mvn -B verify` passed 30 tests, with zero failures, errors or skips. The five new tests used real PostgreSQL and an isolated mock gateway for saved-price order reuse, unauthorized access, HMAC validation, capture versus authorization, out-of-order and duplicate webhooks, rollback and retry, late-capture refund recovery and partial approval.
- Resume with a Razorpay Test Mode key ID, API key secret and separate webhook secret configured in the local backend. Enable automatic capture and configure the test webhook events listed in the [Razorpay setup guide](docs/RAZORPAY_SETUP.md). Verify an actual sandbox capture, booking confirmation, webhook delivery and a test refund before marking Phase 5 complete and beginning Phase 6 dashboards and JaaS.

## Phase 4 complete

- `V4__booking_reservations.sql` stores durable booking and quote snapshots, UTC intervals, tutor timezone, expiry, idempotency keys and cancellation audit. PostgreSQL exclusion constraints prevent overlapping active tutor ranges including buffers and overlapping student lesson times.
- Students review and reserve a slot from tutor details. Both dashboards link to paginated upcoming and history lists, participant-only details and cancellation. An unpaid hold displays its deadline. Published hours allow instant hold creation without a tutor approval step.
- `POST /api/v1/bookings`, `GET /api/v1/bookings`, `GET /api/v1/bookings/{id}`, and `POST /api/v1/bookings/{id}/cancel` are implemented. See the [API reference](docs/API.md).
- Creation locks the student and tutor rows, rechecks the schedule and quote, and supports safe retries. Reads exclude expired holds immediately. Creation cleans relevant stale rows, and a PostgreSQL expiry sweep uses bounded `SKIP LOCKED` batches. Defaults are 10 minutes per hold and 30 seconds between scans.
- `mvn -B verify` passed all 25 tests with PostgreSQL 17 Testcontainers. Six new tests covered idempotency, authorization, audit and cancellation, simultaneous requests, non-identical overlap, adjacent ranges, quote checks, expiry restoration and the verified-payment transition race. Existing daylight-saving tests passed.
- Frontend typecheck, lint and production build passed. Initial JavaScript is 129.03 kB gzip. Edge browser smoke passed against Spring and disposable PostgreSQL. A student at 390 px created and reloaded an unpaid hold, saw the slot blocked, then verified release and history after a tutor at 1280 px opened and cancelled it from their dashboard.
- Phase 5 should verify and deduplicate payment events before calling the internal `BookingLifecycle.confirmVerifiedPayment` transition in the payment transaction. Handle captures arriving after expiry and refunds for cancelled confirmed sessions when checkout is integrated.

Last updated 2026-11-28 (Asia/Calcutta).

## Phase 3 complete

- Tutors manage recurring weekly windows, date-specific replacements and closures, session duration and buffers in their profile timezone. Schedule writes validate overlaps and require a current revision.
- Public discovery supports PostgreSQL full-text search, subject, language, price and experience filters, keyset pagination, profile details, and timezone-aware slots. The scheduled slot buffer is applied to the start-time cadence within a window and when checking occupied intervals.
- Migration `V3__availability_and_discovery.sql` adds schedule settings, days, windows and overlap constraints, plus search and sort indexes. Phase 1 and 2 migrations are preserved.
- Added the backend `availability` and `discovery` packages, React availability and discovery pages, dashboard entry, public GET routes, request validation, and two backend test classes.
- `mvn -B verify` passed all 19 tests with PostgreSQL 17 Testcontainers. This includes the 15 Phase 2 and earlier tests, plus four tests for schedule authorization, validation and persistence, directory search and pagination, DST, exceptions, and supplied occupied intervals.
- Frontend typecheck, lint and production build passed. Initial Vite JavaScript is 128.97 kB gzip.
- Edge browser smoke against Spring and disposable PostgreSQL passed. A tutor at 1280 px created and reloaded weekly windows, configured duration and buffer, closed a Monday and added Tuesday hours. A student at 390 px was redirected from schedule management, filtered real tutors, opened the public detail, and verified the closure and computed extra availability.
- Next phase is booking. Connect `BookingConflicts` to active reservations and holds. Revalidate availability inside the booking transaction under the same tutor user-row lock, and add database-level overlap protection for concurrent reservations. Slot responses are informational until booking is implemented.

## Phase 2 complete

Students and tutors can open **Dashboard → Edit profile**, create and edit their own profiles, select real catalogue subjects, and upload or replace their profile photos. The editor displays the account email, field validation, loading and retry states, and save and upload feedback. Tutor rates are saved in integer paise.

### Database and API

- `V2__profiles_and_subjects.sql` adds student and tutor profile tables, the subject catalogue, and the two role-specific subject join tables. It seeds five active subjects.
- `V2_1__profile_avatars.sql` adds one bounded PNG per account with cascading account deletion for the default PostgreSQL provider.
- `GET /api/v1/subjects` lists active subjects. `GET` and `PUT /api/v1/profiles/{student|tutor}/me` operate on the corresponding signed-in role. `GET` and multipart `POST /api/v1/profiles/me/avatar` read or replace the caller's photo.
- Photos accept JPEG and PNG up to 5 MiB and 4096 pixels per side. Decoded images are normalized to PNG up to 512 pixels per side. The read endpoint requires a bearer token and disables caching.

### Changes

- Backend profile package, user-row locking, the public subject route, request error handling, avatar provider configuration, and Flyway migrations.
- Frontend profile editor, role-protected route, dashboard entry, input error associations, and TypeScript check of the referenced projects.
- PostgreSQL integration tests in `ProfileIntegrationTest` and atomic file replacement test in `FilesystemAvatarStorageTest`.
- Updated the API reference, feature inventory, and README storage instructions.

### Verification

- `mvn -B verify` passed with Docker and PostgreSQL 17 Testcontainers. All 15 tests passed, with zero failures, errors, or skips. The new tests cover the public catalogue, persisted profile updates, subject/timezone validation, unauthorized and cross-role access, account isolation, image validation, normalization, and filesystem replacement.
- `npm run typecheck`, `npm run lint`, and `npm run build` passed. The initial Vite JavaScript bundle is 128.50 kB gzip.
- Edge browser smoke tests used the built frontend, the running Spring application and disposable PostgreSQL. Student at 390 px and tutor at 1440 px both registered, showed required-field validation, saved a profile and subject, uploaded a PNG, and recovered the saved profile and photo after reload. Both layouts fit their viewport.

### Remaining Phase 2 limits

- PostgreSQL is the default photo store. The configurable filesystem adapter was tested on local disk. Provider changes require a separate image migration, and filesystem deployments require persistent storage. No hosted storage adapter is configured.
