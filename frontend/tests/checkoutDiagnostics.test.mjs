import assert from "node:assert/strict";
import { test } from "node:test";
import { checkoutDiagnosticsEnabled, createCheckoutReport } from "../node_modules/.tmp/checkout-diagnostics/checkoutDiagnostics.js";

function fixture() {
  let time = Date.parse("2026-11-28T10:00:00Z");
  const data = new Map();
  const storage = {
    getItem: key => data.get(key) ?? null,
    setItem: (key, value) => data.set(key, value),
    removeItem: key => data.delete(key),
  };
  return {
    report: (owner = "student") => createCheckoutReport(owner, () => storage, () => time),
    advance: milliseconds => { time += milliseconds; },
    data,
  };
}

test("reports require development mode and explicit opt-in", () => {
  assert.equal(checkoutDiagnosticsEnabled(false, "?checkoutDebug=1"), false);
  assert.equal(checkoutDiagnosticsEnabled(true, ""), false);
  assert.equal(checkoutDiagnosticsEnabled(true, "?checkoutDebug=0"), false);
  assert.equal(checkoutDiagnosticsEnabled(true, "?checkoutDebug=1"), true);
});

test("lifecycle events survive a fresh report instance and stay account-scoped", () => {
  const { report } = fixture();
  const events = ["order_ready", "sdk_ready", "open_called", "failure_callback", "dismissed",
    "success_callback", "verification_response_error", "verification_response_ok"];
  for (const event of events) report().append(event, "order_Example", "CAPTURED");
  const entries = report().read();
  assert.deepEqual(entries.map(entry => entry.event), events);
  assert(entries.every(entry => entry.timestamp === "2026-11-28T10:00:00.000Z" && entry.orderId === "order_Example"));
  assert.equal(entries.at(-1).outcome, "CAPTURED");
  assert.equal(entries[0].outcome, undefined);
  assert.deepEqual(report("other-student").read(), []);
  report().clear();
  assert.deepEqual(report().read(), []);
});

test("stored data and inputs are projected onto the safe schema", () => {
  const { report, data } = fixture();
  report().append("order_ready", "pay_PrivateId");
  report().append("verification_response_ok", "order_Allowed", { signature: "private" });
  const key = [...data.keys()][0];
  const saved = JSON.parse(data.get(key));
  saved[1].paymentId = "pay_PrivateId";
  saved[1].signature = "private";
  saved[1].contact = "private";
  saved.push({ ...saved[1], event: "uncategorized payload" });
  data.set(key, JSON.stringify(saved));
  assert.deepEqual(report().read(), [
    { timestamp: "2026-11-28T10:00:00.000Z", event: "order_ready" },
    { timestamp: "2026-11-28T10:00:00.000Z", event: "verification_response_ok", orderId: "order_Allowed" },
  ]);
});

test("reports are bounded and exclude expired events", () => {
  const { report, advance } = fixture();
  const current = report();
  for (let index = 0; index <= 100; index++) current.append("open_called", "order_" + index);
  assert.equal(current.read().length, 100);
  assert.equal(current.read()[0].orderId, "order_1");
  advance(24 * 60 * 60 * 1000 + 1);
  assert.deepEqual(report().read(), []);
});

test("unavailable storage still allows a report for the current tab", () => {
  const report = createCheckoutReport("student", () => { throw new Error("Storage blocked"); });
  report.append("dismissed", "order_Test");
  assert.equal(report.read()[0].event, "dismissed");
  report.clear();
  assert.deepEqual(report.read(), []);
});
