import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, ArrowUpRight, CreditCard, ReceiptText, ShieldCheck } from "lucide-react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { Button } from "@/components/ui/Button";
import { PageSkeleton } from "@/components/ui/Skeleton";
import { api, getApiErrorMessage } from "@/lib/api";
import { checkoutDiagnosticsEnabled, createCheckoutReport } from "@/lib/checkoutDiagnostics";
import { useAuthStore } from "@/stores/authStore";
import type { Booking } from "@/types/booking";

type Attempt = { id: string; status: string; applied: boolean; amount_paise: number };
type Refund = { id: string; status: string; amount_paise: number; provider_id: string | null; reason?: string };
type Transaction = { order_id: string; booking_id: string; subject_name: string; tutor_name: string; student_name: string;
  amount_paise: number; booking_status: string; attempts: Attempt[]; refunds: Refund[] };
type Ledger = { transactions: Transaction[]; total: number; completedNetPaise: number };
type Order = { orderId: string; amountPaise: number; keyId: string; currency: string };
type Callback = { razorpay_order_id: string; razorpay_payment_id: string; razorpay_signature: string };
type CheckoutInstance = { open(): void; on(event: string, handler: () => void): void };
type CheckoutOptions = { key: string; amount: number; currency: string; order_id: string; name: string; description: string;
  handler: (payment: Callback) => void; modal: { ondismiss: () => void }; theme: { color: string } };
type CheckoutConstructor = new (options: CheckoutOptions) => CheckoutInstance;
const money = (paise: number) => new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" }).format(paise / 100);
const date = (value: string) => new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
const panel = "rounded-2xl border border-border-default bg-white p-5 shadow-card sm:p-7";
const shell = "mx-auto max-w-6xl px-4 py-8 sm:px-6 sm:py-12";
let checkoutScript: Promise<CheckoutConstructor> | undefined;

function loadCheckout() {
  const browser = window as Window & { Razorpay?: CheckoutConstructor };
  if (browser.Razorpay) return Promise.resolve(browser.Razorpay);
  checkoutScript ??= new Promise<CheckoutConstructor>((resolve, reject) => {
    const script = document.createElement("script");
    script.src = "https://checkout.razorpay.com/v1/checkout.js";
    script.async = true;
    const failed = () => { script.remove(); checkoutScript = undefined; reject(new Error("Couldn’t load Razorpay Checkout.")); };
    script.onerror = failed;
    script.onload = () => browser.Razorpay ? resolve(browser.Razorpay) : failed();
    document.head.appendChild(script);
  });
  return checkoutScript;
}

export function CheckoutPage() {
  const { id } = useParams();
  const [search] = useSearchParams();
  const user = useAuthStore(s => s.user);
  const debug = import.meta.env.DEV && checkoutDiagnosticsEnabled(true, search.toString());
  return id && user ? <Checkout key={user.id + id + debug} id={id} owner={user.id} debug={debug} /> : null;
}

function Checkout({ id, owner, debug }: { id: string; owner: string; debug: boolean }) {
  const [callback, setCallback] = useState<Callback>();
  const [notice, setNotice] = useState<"closed" | "failed" | "verifying" | null>(null);
  const [open, setOpen] = useState(false);
  const [report] = useState(() => debug ? createCheckoutReport(owner, () => window.localStorage) : null);
  const [entries, setEntries] = useState(() => report?.read() ?? []);
  const [copyStatus, setCopyStatus] = useState("");
  const reportText = JSON.stringify(entries, null, 2);
  const traceCheckout = (...args: Parameters<ReturnType<typeof createCheckoutReport>["append"]>) => {
    if (report) {
      setEntries(report.append(...args));
      setCopyStatus("");
    }
  };
  const client = useQueryClient();
  const booking = useQuery({ queryKey: ["bookings", owner, id], staleTime: 0, refetchInterval: 3000,
    queryFn: async () => (await api.get<Booking>("/bookings/" + id)).data });
  const ledger = useLedger(owner, id);
  const transaction = ledger.data?.transactions[0];
  const pending = transaction?.attempts.some(attempt => ["AUTHORIZED", "CAPTURED"].includes(attempt.status));
  const refresh = () => {
    void client.invalidateQueries({ queryKey: ["payments", owner] });
    void client.invalidateQueries({ queryKey: ["bookings", owner] });
    void client.invalidateQueries({ queryKey: ["dashboard", owner] });
    void client.invalidateQueries({ queryKey: ["tutors"] });
  };
  const verify = useMutation({
    mutationFn: async (details: Callback) => api.post<{ status?: unknown }>("/payments/verify", {
      orderId: details.razorpay_order_id, paymentId: details.razorpay_payment_id, signature: details.razorpay_signature,
    }),
    onSuccess: (response, details) => {
      traceCheckout("verification_response_ok", details.razorpay_order_id, response.data?.status);
      setCallback(undefined);
      refresh();
    },
    onError: (_error, details) => {
      traceCheckout("verification_response_error", details.razorpay_order_id);
      refresh();
    },
  });
  const launch = useMutation({
    mutationFn: async () => {
      const order = await api.post<Order>("/payments/orders", { bookingId: id }).then(response => response.data, error => {
        traceCheckout("order_error");
        throw error;
      });
      traceCheckout("order_ready", order.orderId);
      const Razorpay = await loadCheckout().catch(error => {
        traceCheckout("sdk_error", order.orderId);
        throw error;
      });
      traceCheckout("sdk_ready", order.orderId);
      const checkout = new Razorpay({
        key: order.keyId, amount: order.amountPaise, currency: order.currency, order_id: order.orderId,
        name: "E-Tutor", description: booking.data?.subjectName ?? "Tutoring session",
        theme: { color: "#172138" },
        handler: details => {
          traceCheckout("success_callback", order.orderId);
          setOpen(false); setNotice("verifying"); setCallback(details); verify.mutate(details);
        },
        modal: { ondismiss: () => {
          traceCheckout("dismissed", order.orderId);
          setOpen(false); setNotice(current => current ?? "closed"); refresh();
        } },
      });
      checkout.on("payment.failed", () => {
        traceCheckout("failure_callback", order.orderId);
        setNotice("failed");
        refresh();
      });
      setOpen(true);
      try {
        checkout.open();
        traceCheckout("open_called", order.orderId);
      } catch (error) {
        traceCheckout("open_error", order.orderId);
        setOpen(false);
        throw error;
      }
    },
    onMutate: () => setNotice(null),
    onError: refresh,
  });
  if (booking.isPending) return <PageSkeleton />;
  if (booking.isError) return <div className={shell}><Failure error={booking.error} retry={() => void booking.refetch()} /></div>;
  const item = booking.data;
  const confirmed = item.status === "CONFIRMED" || item.status === "COMPLETED";
  const payable = item.status === "PENDING_PAYMENT" && !pending;
  const unappliedCapture = transaction?.attempts.some(attempt => attempt.status === "CAPTURED" && !attempt.applied);
  return <div className="bg-surface-cream"><main className={shell}>
    <Link to={"/bookings/" + id} className="inline-flex items-center gap-2 text-sm font-semibold"><ArrowLeft size={16} /> Booking details</Link>
    <h1 className="mb-6 mt-4 text-3xl font-bold text-navy-900 sm:text-4xl">{confirmed ? "Booking confirmed" : "Session checkout"}</h1>
    <div className="grid gap-5 md:grid-cols-[3fr_2fr]">
      <section className={panel}>
        <div className="mb-4 inline-flex rounded-xl bg-brand-tint p-3 text-navy-900"><CreditCard size={24} /></div>
        <h2 className="text-xl font-semibold">{item.subjectName} with {item.tutorName}</h2>
        <p className="mt-2 text-sm text-text-secondary">{date(item.start)} local time · {item.durationMinutes} minutes</p>
        {confirmed ? <p role="status" className="mt-4 rounded-lg bg-accent-green p-3 text-sm">Payment verified. Your booking details are ready.</p> :
          item.status === "PENDING_PAYMENT" ? <p className="mt-4 rounded-lg bg-surface-muted p-3 text-sm">Reserved until {date(item.expiresAt)} local time.</p> :
            <p role="status" className="mt-4 rounded-lg bg-surface-muted p-3 text-sm">The booking is {item.status.toLowerCase()}. Review your transaction below for payment or refund status.</p>}
        {!confirmed && unappliedCapture && <p role="status" className="mt-3 text-sm">
          Razorpay recorded a payment that could not confirm this booking. See the refund status below.
        </p>}
        {!confirmed && !unappliedCapture && notice === "verifying" && !verify.isError && <p role="status" className="mt-3 text-sm">
          Checking your payment with Razorpay…
        </p>}
        {payable && notice === "failed" && <p role="alert" className="mt-3 text-sm text-red-700">
          The payment attempt failed. Check your payment method and try again while the hold is active.
        </p>}
        {payable && notice === "closed" && <p role="status" className="mt-3 text-sm">
          Checkout closed. If you did not submit a payment, you can reopen checkout while your hold is active.
        </p>}
        {launch.isError && <p role="alert" className="mt-3 text-sm text-red-700">{getApiErrorMessage(launch.error, launch.error.message)}</p>}
        {verify.isError && <div className="mt-3"><p role="alert" className="mb-2 text-sm text-red-700">
          {getApiErrorMessage(verify.error, "Couldn’t verify yet. Retry verification before attempting another payment.")}</p>
          {callback && <Button variant="secondary" onClick={() => verify.mutate(callback)}>Retry verification</Button>}</div>}
      </section>
      <aside className={panel}>
        <h2 className="text-lg font-semibold">Order summary</h2>
        <dl className="mt-4 space-y-3 text-sm">
          <div className="flex justify-between gap-3"><dt>One tutoring session</dt><dd>{money(item.pricePaise)}</dd></div>
          <div className="flex justify-between gap-3 border-t border-border-default pt-3 text-base font-semibold"><dt>{confirmed ? "Total paid" : item.status === "PENDING_PAYMENT" ? "Total due" : "Agreed total"}</dt><dd>{money(item.pricePaise)}</dd></div>
        </dl>
        {payable && <Button className="mt-5 w-full" disabled={open || launch.isPending || verify.isPending || !!callback || ledger.isError || ledger.isPending}
          onClick={() => launch.mutate()}>{launch.isPending ? "Opening checkout…" : open ? "Checkout open" : "Pay with Razorpay"}</Button>}
        {pending && !confirmed && item.status === "PENDING_PAYMENT" && <p role="status" className="mt-4 text-sm">Waiting for payment verification. Please keep this page open.</p>}
        <p className="mt-4 flex items-center gap-2 text-xs text-text-secondary"><ShieldCheck size={16} /> Payment details are handled by Razorpay.</p>
      </aside>
    </div>
    <div className="mt-5">
      {ledger.isError && <Failure error={ledger.error} retry={() => void ledger.refetch()} />}
      {transaction && <TransactionCard transaction={transaction} tutor={false} />}
      <Link className="mt-4 inline-flex items-center gap-2 text-sm font-semibold underline" to="/payments">Payment history <ArrowUpRight size={15} /></Link>
      {report && <section className={`mt-5 ${panel}`}>
        <h2 className="font-semibold text-navy-900">Checkout diagnostics</h2>
        <p className="my-2 text-sm text-text-secondary">Development only. The report keeps up to 100 events from the last 24 hours for this account in this browser. Times are in UTC.</p>
        <textarea aria-label="Checkout diagnostic report" readOnly rows={8} value={reportText}
          className="w-full rounded-lg border border-border-default bg-surface-muted p-3 font-mono text-xs" />
        <div className="mt-3 flex flex-wrap gap-2">
          <Button variant="secondary" disabled={!entries.length} onClick={async () => {
            try {
              await navigator.clipboard.writeText(reportText);
              setCopyStatus("Report copied.");
            } catch { setCopyStatus("Select the report above and press Ctrl+C to copy it."); }
          }}>Copy diagnostic report</Button>
          <Button variant="secondary" disabled={!entries.length} onClick={() => {
            report.clear();
            setEntries([]);
            setCopyStatus("Report cleared.");
          }}>Clear report</Button>
        </div>
        {copyStatus && <p role="status" className="mt-2 text-sm">{copyStatus}</p>}
      </section>}
    </div>
  </main></div>;
}

function useLedger(owner: string, bookingId?: string, page = 0) {
  return useQuery({
    queryKey: ["payments", owner, bookingId ?? "all", page], staleTime: 0, refetchInterval: bookingId ? 3500 : false,
    queryFn: async () => (await api.get<Ledger>("/payments", { params: { bookingId, page } })).data,
  });
}

export default function PaymentsPage() {
  const user = useAuthStore(s => s.user);
  const { id } = useParams();
  return user ? <History key={user.id + (id ?? "")} owner={user.id} tutor={user.role === "TUTOR"} booking={id} /> : null;
}

function History({ owner, tutor, booking }: { owner: string; tutor: boolean; booking?: string }) {
  const [page, setPage] = useState(0);
  const history = useLedger(owner, booking, page);
  return <main className={shell}>
    <Link to={booking ? "/bookings/" + booking : "/dashboard"} className="inline-flex items-center gap-2 text-sm font-semibold"><ArrowLeft size={16} /> {booking ? "Booking details" : "Dashboard"}</Link>
    <h1 className="mb-2 mt-4 text-3xl font-bold text-navy-900 sm:text-4xl">{booking ? "Transaction details" : tutor ? "Earnings & transactions" : "Payment history"}</h1>
    <p className="mb-5 text-sm text-text-secondary">{tutor ? "Review collections and refunds for your sessions." : "Review payment attempts and refunds for your bookings."}</p>
    {history.isPending ? <PageSkeleton /> : history.isError ? <Failure error={history.error} retry={() => void history.refetch()} /> :
      <div className="space-y-4">
        {tutor && !booking && <section className="rounded-2xl bg-navy-900 p-6 text-white"><h2 className="text-sm font-medium">Net collected on completed sessions</h2>
          <p className="mt-2 text-3xl font-bold">{money(history.data.completedNetPaise)}</p><p className="mt-2 text-xs text-white/80">Verified collections after processed refunds, before any tutor payout.</p></section>}
        {!history.data.transactions.length && <div className={panel}><ReceiptText aria-hidden="true" className="mb-3 text-navy-900" />
          <p role="status">No recorded transactions yet.</p><Link to="/bookings" className="mt-3 inline-block text-sm underline">View bookings</Link></div>}
        {history.data.transactions.map(transaction => <TransactionCard key={transaction.order_id} transaction={transaction} tutor={tutor} />)}
        <nav aria-label="Transaction pages" className="flex gap-3">
          {page > 0 && <Button variant="secondary" onClick={() => setPage(page - 1)}>Previous</Button>}
          {(page + 1) * 20 < history.data.total && <Button onClick={() => setPage(page + 1)}>Next</Button>}
        </nav>
      </div>}
  </main>;
}

const statuses: Record<string, string> = {
  AUTHORIZED: "Authorized", FAILED: "Failed", CAPTURED: "Captured", REQUESTED: "Under review",
  QUEUED: "Refund queued", PENDING: "Refund processing", PROCESSED: "Refunded",
};

function TransactionCard({ transaction, tutor }: { transaction: Transaction; tutor: boolean }) {
  const applied = transaction.attempts.find(attempt => attempt.applied);
  const refunded = transaction.refunds.filter(item => item.status === "PROCESSED").reduce((sum, item) => sum + item.amount_paise, 0);
  return <article className={panel}>
    <div className="flex flex-wrap justify-between gap-3">
      <div><h2 className="font-semibold text-navy-900">{transaction.subject_name} with {tutor ? transaction.student_name : transaction.tutor_name}</h2>
        <p className="mt-1 break-all text-xs text-text-secondary">{transaction.order_id}</p></div>
      <strong>{money(transaction.amount_paise)}</strong>
    </div>
    <div className="mt-4 grid gap-4 sm:grid-cols-2">
      <div><h3 className="text-sm font-semibold">Payment attempts</h3>
        {!transaction.attempts.length && <p className="mt-2 text-sm">Awaiting payment</p>}
        {transaction.attempts.map(item => <p key={item.id} className="mt-2 break-all text-sm">{statuses[item.status]} · {money(item.amount_paise)}<span className="block text-xs text-text-secondary">{item.id}</span></p>)}</div>
      <div><h3 className="text-sm font-semibold">Refunds</h3>
        {!transaction.refunds.length && <p className="mt-2 text-sm">No refunds recorded</p>}
        {transaction.refunds.map(item => <div key={item.id} className="mt-2 break-words text-sm">
          <p>{statuses[item.status]} · {money(item.amount_paise)}</p>
          {item.reason && <p className="text-xs text-text-secondary">{item.reason}</p>}
          {item.provider_id && <p className="break-all text-xs text-text-secondary">{item.provider_id}</p>}
        </div>)}</div>
    </div>
    <Link className="mt-4 inline-block text-sm font-semibold underline" to={"/bookings/" + transaction.booking_id}>View booking</Link>
    {!tutor && applied && refunded < applied.amount_paise && transaction.booking_status === "CANCELLED" &&
      !transaction.refunds.some(item => ["REQUESTED", "QUEUED", "PENDING"].includes(item.status)) &&
      <RefundForm booking={transaction.booking_id} />}
  </article>;
}

function RefundForm({ booking }: { booking: string }) {
  const [reason, setReason] = useState("");
  const [key, setKey] = useState(() => crypto.randomUUID());
  const client = useQueryClient();
  const refund = useMutation({
    mutationFn: async () => api.post("/payments/bookings/" + booking + "/refund-requests", { reason },
      { headers: { "Idempotency-Key": key } }),
    onSuccess: () => { void client.invalidateQueries({ queryKey: ["payments"] }); },
  });
  return <form className="mt-4 space-y-2 border-t border-border-default pt-4" onSubmit={event => { event.preventDefault(); refund.mutate(); }}>
    <label className="grid gap-2 text-sm font-medium">Reason for refund review
      <textarea className="rounded-lg border border-border-default p-2" required maxLength={300} value={reason}
        disabled={refund.isPending} onChange={event => { setReason(event.target.value); setKey(crypto.randomUUID()); }} /></label>
    <Button type="submit" variant="secondary" disabled={!reason.trim() || refund.isPending || refund.isSuccess}>Request refund review</Button>
    {refund.isSuccess && <p role="status" className="text-sm">Refund request received.</p>}
    {refund.isError && <p role="alert" className="text-sm text-red-700">{getApiErrorMessage(refund.error)}</p>}
  </form>;
}

function Failure({ error, retry }: { error: unknown; retry: () => void }) {
  return <div className={panel}><p role="alert" className="mb-3 text-sm text-red-700">{getApiErrorMessage(error, "Couldn’t load payment details.")}</p>
    <Button variant="secondary" onClick={retry}>Try again</Button></div>;
}
