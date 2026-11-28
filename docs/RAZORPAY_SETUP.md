# Razorpay checkout setup

Use a Razorpay Test Mode account managed by an authorized project operator. The local integration tests use a mocked provider and never call Razorpay. Real sandbox checkout needs an account's test credentials and test webhook configuration.

## Configure Test Mode

1. In the [Razorpay dashboard](https://dashboard.razorpay.com/), select **Test Mode**, then open **Account & Settings → API Keys** and generate test credentials. Follow the [Razorpay integration guide](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/) for test checkout.
2. Set these values in the backend process environment or the ignored development file `backend/.env`. Restart Spring Boot after changing them.

   | Variable | Value |
   |---|---|
   | `RAZORPAY_MODE` | `test` (default) |
   | `RAZORPAY_KEY_ID` | Dashboard-issued test public key ID, beginning with `rzp_test_` |
   | `RAZORPAY_KEY_SECRET` | Matching dashboard API key secret |
   | `RAZORPAY_WEBHOOK_SECRET` | A separate random webhook secret, equal to the value configured for the endpoint |

   Keep the two secrets in backend configuration. The order endpoint returns only the public key ID. Empty values and the example placeholders keep checkout disabled.
3. Verify that payments are set to auto-capture in the test dashboard. E-Tutor treats an authorization as pending until a captured payment is verified.
4. Configure the Test Mode webhook endpoint to end in `/api/v1/webhooks/razorpay`. Select `payment.authorized`, `payment.captured`, `payment.failed`, `refund.created`, `refund.processed`, and `refund.failed`. Set the webhook secret to the backend value. [Webhook validation and delivery](https://razorpay.com/docs/webhooks/validate-test/)

## Verify locally

### Temporary Windows webhook URL

Start Spring Boot from `backend` so the dev profile loads its ignored `.env`. The standard HTTP port is 8080. Confirm the startup log if you use a port override. Leave the existing PostgreSQL configuration in place.

Razorpay lists [zrok](https://razorpay.com/docs/webhooks/validate-test/) for local webhook testing. Follow the [Windows install guide](https://netfoundry.io/docs/zrok/guides/install/windows/) for zrok 2 and let the project account operator [enable the environment](https://netfoundry.io/docs/zrok/get-started/enable-env/) with their account token in a private terminal.

In the repository root, run the first command in one PowerShell window and the second in another. If zrok is installed outside PATH, invoke its full executable path.

```powershell
node .\scripts\razorpay-webhook-relay.mjs 8080
```

```powershell
zrok2 share public --headless http://127.0.0.1:18765
```

Copy the actual HTTPS origin printed by zrok and append `/api/v1/webhooks/razorpay`. The relay forwards only that POST path, preserving body bytes and signature headers. Keep both terminals running during the test. Stop the share with Ctrl+C when finished. A new temporary share can generate a new URL.

### Test checklist

- Run the usual Spring Boot and React development processes. Create a student hold, open checkout, and use the payment options documented for Razorpay Test Mode. Verify that the booking confirms only after the backend records a capture.
- Razorpay cannot send a webhook to localhost. Use a project-approved HTTPS test endpoint or forward only the webhook path through an explicitly authorized tunnel. Keep the rest of the local service private. Use the dashboard delivery logs to verify response codes and retry a test delivery where available. Automated tests also cover duplicated and out-of-order events without network access to Razorpay.
- Test cancellation and refund review. An authorized administrator can list requests at `GET /api/v1/payments/refunds/requests` and approve all or part of the remaining captured amount at `POST /api/v1/payments/refunds/{id}/approve`. Review the provider and local status after the worker submits the refund. [Normal refund idempotency](https://razorpay.com/docs/api/refunds/normal-refunds-idempotent/)
- An unmatched signed event rolls back and returns a failure so the provider can retry. If delivery retries are exhausted, reconcile the provider transaction in the dashboard and replay the original event after resolving the cause. Use the same refund request identity for a provider retry.

## Production configuration

Use a separate production database, secrets store, live merchant credentials and live webhook endpoint after authorized production approval and successful sandbox verification. Set `RAZORPAY_MODE=live` with matching live credentials and a separate webhook secret. Keep test and production records isolated. Require HTTPS and an ingress request-body limit for webhooks. Configure monitoring for webhook failures and aging queued refunds. Apply refund decisions through E-Tutor so approval and transaction totals stay aligned. Tutor payouts are outside this phase.
