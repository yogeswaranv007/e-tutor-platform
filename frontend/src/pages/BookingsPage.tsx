import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useParams } from "react-router-dom";
import { Button } from "@/components/ui/Button";
import { PageSkeleton } from "@/components/ui/Skeleton";
import { api, getApiErrorMessage } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import { ClassroomLink } from "@/components/ClassroomLink";
import { classroomWindow } from "@/lib/classroom";
import { bookingLabels as labels, type Booking } from "@/types/booking";
type Page = { bookings: Booking[]; total: number; page: number; size: number };
const price = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });
const date = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });
const shell = "mx-auto max-w-4xl px-4 py-8 sm:px-6 sm:py-12";
const panel = "rounded-2xl border border-border-default bg-white p-5 shadow-card sm:p-6";

export default function BookingsPage() {
  const { id } = useParams();
  const user = useAuthStore(state => state.user);
  if (!user) return null;
  return id ? <Detail key={user.id + id} id={id} owner={user.id} tutor={user.role === "TUTOR"} />
    : <List key={user.id} owner={user.id} tutor={user.role === "TUTOR"} />;
}

function List({ owner, tutor }: { owner: string; tutor: boolean }) {
  const [history, setHistory] = useState(false);
  const [page, setPage] = useState(0);
  const list = useQuery({
    queryKey: ["bookings", owner, history, page], staleTime: 0, refetchInterval: 5000,
    queryFn: async () => (await api.get<Page>("/bookings", { params: { history, page } })).data,
  });
  return <main className={shell}>
    <Link className="text-sm underline" to="/dashboard">Back to dashboard</Link>
    <h1 className="my-4 text-3xl font-bold text-navy-900">{tutor ? "Tutor bookings" : "My bookings"}</h1>
    <div className="mb-6 flex flex-wrap gap-3">
      {[false, true].map(value => <Button key={String(value)} variant={history === value ? "primary" : "secondary"}
        aria-pressed={history === value} onClick={() => { setHistory(value); setPage(0); }}>
        {value ? "Booking history" : "Upcoming & holds"}
      </Button>)}
    </div>
    {list.isPending ? <PageSkeleton /> : list.isError ? <Retry error={list.error} retry={() => void list.refetch()} /> :
      <>
        {list.data.bookings.length === 0 && <div className={panel}>
          <p role="status">{history ? "No bookings on this page." : "No upcoming sessions or active holds on this page."}</p>
          {!tutor && <Link className="mt-3 inline-block underline" to="/tutors">Find a tutor</Link>}
        </div>}
        <ul className="space-y-3">{list.data.bookings.map(item => <li key={item.id} className={panel}>
          <div className="flex flex-wrap items-start justify-between gap-2">
            <h2 className="font-semibold">{item.subjectName} with {tutor ? item.studentName : item.tutorName}</h2>
            <span className="rounded-full bg-surface-cream px-3 py-1 text-xs font-semibold">{labels[item.status]}</span>
          </div>
          <p className="my-2 text-sm">{date.format(new Date(item.start))} · {item.durationMinutes} min · {price.format(item.pricePaise / 100)}</p>
          <Link to={"/bookings/" + item.id} className="text-sm font-semibold underline">View booking <span className="sr-only">{item.subjectName} with {tutor ? item.studentName : item.tutorName}</span></Link>
        </li>)}</ul>
        <nav className="mt-5 flex flex-wrap gap-3" aria-label="Booking pages">
          {page > 0 && <Button variant="secondary" onClick={() => setPage(page - 1)}>Previous page</Button>}
          {(page + 1) * list.data.size < list.data.total && <Button onClick={() => setPage(page + 1)}>Next page</Button>}
        </nav>
      </>}
  </main>;
}

function Detail({ id, owner, tutor }: { id: string; owner: string; tutor: boolean }) {
  const client = useQueryClient();
  const key = ["bookings", owner, id];
  const detail = useQuery({
    queryKey: key, staleTime: 0, refetchInterval: query => query.state.data?.status === "PENDING_PAYMENT" ? 3000 : false,
    queryFn: async () => (await api.get<Booking>("/bookings/" + id)).data,
  });
  const [confirm, setConfirm] = useState(false);
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1_000);
    return () => window.clearInterval(timer);
  }, []);
  const cancel = useMutation({
    mutationFn: async () => (await api.post<Booking>("/bookings/" + id + "/cancel")).data,
    onSuccess: data => {
      client.setQueryData(key, data);
      setConfirm(false);
      void client.invalidateQueries({ queryKey: ["bookings", owner] });
      void client.invalidateQueries({ queryKey: ["dashboard", owner] });
      void client.invalidateQueries({ queryKey: ["tutors"] });
    },
    onError: () => { void detail.refetch(); },
  });
  const complete = useMutation({
    mutationFn: async () => (await api.post<Booking>(`/sessions/${id}/complete`)).data,
    onSuccess: data => {
      client.setQueryData(key, data);
      void client.invalidateQueries({ queryKey: ["bookings", owner] });
      void client.invalidateQueries({ queryKey: ["dashboard", owner] });
      void client.invalidateQueries({ queryKey: ["payments"] });
    },
  });
  const item = detail.data;
  return <main className={shell}>
    <Link className="text-sm underline" to="/bookings">Back to bookings</Link>
    <h1 className="my-4 text-3xl font-bold text-navy-900">Booking details</h1>
    {detail.isPending ? <PageSkeleton /> : detail.isError ? <Retry error={detail.error} retry={() => void detail.refetch()} /> :
      item && <section className={panel}>
        <h2 className="text-xl font-semibold">{item.subjectName} with {tutor ? item.studentName : item.tutorName}</h2>
        <dl className="my-4 grid gap-4 text-sm sm:grid-cols-2">
          <div><dt className="font-medium">Status</dt><dd>{labels[item.status]}</dd></div>
          <div><dt className="font-medium">Payment</dt><dd>{item.confirmedAt ? "Verified payment recorded" : "Unpaid"}</dd></div>
          <div><dt className="font-medium">Session (your local time)</dt><dd>{date.format(new Date(item.start))} – {date.format(new Date(item.end))}</dd></div>
          <div><dt className="font-medium">Tutor’s timezone</dt><dd>{item.timezone}</dd></div>
          <div><dt className="font-medium">Duration</dt><dd>{item.durationMinutes} minutes</dd></div>
          <div><dt className="font-medium">Agreed price</dt><dd>{price.format(item.pricePaise / 100)}</dd></div>
          {item.cancelledAt && <div><dt className="font-medium">Cancelled at</dt><dd>{date.format(new Date(item.cancelledAt))}</dd></div>}
        </dl>
        {item.status === "PENDING_PAYMENT" && <p role="status" className="mb-4 rounded-lg bg-brand-tint p-3 text-sm">
          This slot is held until {date.format(new Date(item.expiresAt))} in your local time.
        </p>}
        {item.status === "EXPIRED" && <p role="status" className="mb-4 text-sm">The unpaid hold expired and the slot was released.</p>}
        <div className="mb-5 flex flex-wrap items-center gap-4">
          <ClassroomLink booking={item} now={now} />
          {!tutor && item.status === "PENDING_PAYMENT" && <Link to={"/checkout/" + id} className="rounded-lg bg-navy-900 px-4 py-2.5 text-sm font-semibold text-white">Continue to checkout</Link>}
          <Link to={"/payments/" + id} className="text-sm font-semibold underline">View transactions</Link>
        </div>
        {tutor && classroomWindow(item, now) === "ended" && <Button disabled={complete.isPending}
          onClick={() => complete.mutate()}>{complete.isPending ? "Saving…" : "Mark lesson complete"}</Button>}
        {complete.isError && <p role="alert" className="mt-3 text-sm text-red-700">
          {getApiErrorMessage(complete.error, "Could not complete the lesson.")}
        </p>}
        {complete.isSuccess && <p role="status" className="mt-3 text-sm">Lesson marked complete.</p>}
        {(["PENDING_PAYMENT", "CONFIRMED"].includes(item.status) && Date.parse(item.start) > now) &&
          (confirm ? <div role="group" aria-label="Confirm cancellation" className="flex flex-wrap gap-3">
            <Button disabled={cancel.isPending} onClick={() => cancel.mutate()}>{cancel.isPending ? "Cancelling…" : "Release this slot"}</Button>
            <Button variant="secondary" disabled={cancel.isPending} onClick={() => setConfirm(false)}>Keep booking</Button>
          </div> : <Button variant="secondary" onClick={() => { cancel.reset(); setConfirm(true); }}>Cancel booking</Button>)}
        {cancel.isError && <p role="alert" className="mt-3 text-sm text-red-700">{getApiErrorMessage(cancel.error, "Couldn’t cancel the booking.")}</p>}
        {cancel.isSuccess && <p role="status" className="mt-3 text-sm">Booking cancelled.</p>}
      </section>}
  </main>;
}

function Retry({ error, retry }: { error: unknown; retry: () => void }) {
  return <div className={panel}><p className="mb-3 text-sm text-red-700" role="alert">{getApiErrorMessage(error, "Couldn’t load bookings.")}</p>
    <Button variant="secondary" onClick={retry}>Try again</Button></div>;
}
