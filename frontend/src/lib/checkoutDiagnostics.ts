const labels = [
  "order_ready", "order_error", "sdk_ready", "sdk_error", "open_called", "open_error",
  "dismissed", "success_callback", "failure_callback", "verification_response_ok",
  "verification_response_error",
] as const;
const outcomes = ["AUTHORIZED", "CAPTURED", "FAILED", "PENDING"] as const;

type Label = typeof labels[number];
type Outcome = typeof outcomes[number];
type Entry = { timestamp: string; event: Label; orderId?: string; outcome?: Outcome };
type ReportStorage = Pick<Storage, "getItem" | "setItem" | "removeItem">;
const maxEntries = 100;
const retentionMs = 24 * 60 * 60 * 1000;

export function checkoutDiagnosticsEnabled(development: boolean, search: string) {
  return development && new URLSearchParams(search).get("checkoutDebug") === "1";
}

function sanitize(value: unknown, now: number): Entry | undefined {
  if (!value || typeof value !== "object") return;
  const { timestamp, event, orderId, outcome } = value as Record<string, unknown>;
  if (typeof timestamp !== "string" || !/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{3}Z$/.test(timestamp)) return;
  const time = Date.parse(timestamp);
  if (!Number.isFinite(time) || time < now - retentionMs || time > now || !labels.includes(event as Label)) return;
  const entry: Entry = { timestamp, event: event as Label };
  if (typeof orderId === "string" && /^order_[A-Za-z0-9]{1,64}$/.test(orderId)) entry.orderId = orderId;
  if (event === "verification_response_ok" && outcomes.includes(outcome as Outcome)) entry.outcome = outcome as Outcome;
  return entry;
}

export function createCheckoutReport(owner: string, getStorage: () => ReportStorage, now = Date.now) {
  const key = "etutor:checkout-diagnostics:v1:" + owner;
  let memory: Entry[] = [];
  let storageUnavailable = false;

  function read() {
    try {
      if (!storageUnavailable) {
        const raw = getStorage().getItem(key);
        const saved: unknown = raw && raw.length <= 32000 ? JSON.parse(raw) : [];
        memory = Array.isArray(saved) ? saved.slice(-maxEntries).flatMap(value => {
          const entry = sanitize(value, now());
          return entry ? [entry] : [];
        }) : [];
      }
    } catch {
      storageUnavailable = true;
    }
    return memory.filter(entry => sanitize(entry, now()));
  }

  return {
    read,
    append(event: Label, orderId?: string, outcome?: unknown) {
      const time = now();
      const entry = sanitize({ timestamp: new Date(time).toISOString(), event, orderId, outcome }, time);
      if (!entry) return read();
      memory = [...read(), entry].slice(-maxEntries);
      try { if (!storageUnavailable) getStorage().setItem(key, JSON.stringify(memory)); }
      catch { storageUnavailable = true; }
      return memory;
    },
    clear() {
      memory = [];
      try { getStorage().removeItem(key); }
      catch { storageUnavailable = true; }
    },
  };
}
