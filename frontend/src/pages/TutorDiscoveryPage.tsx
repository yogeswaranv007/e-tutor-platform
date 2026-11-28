import { useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { Button } from "@/components/ui/Button";
import { PageSkeleton } from "@/components/ui/Skeleton";
import { api, getApiErrorMessage } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import type { Booking } from "@/types/booking";

type Subject = { id: string; name: string };
type Tutor = { id: string; fullName: string; languages: string; hourlyRatePaise: number; yearsExperience: number; subjects: Subject[] };
type Directory = { tutors: Tutor[]; nextCursor: string | null };
type Detail = { tutor: Tutor; professionalBio: string; qualifications: string; areasOfExpertise: string | null; timezone: string };
type Slots = { timezone: string; durationMinutes: number; from: string; slots: { start: string; end: string }[] };
const price = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 });
const control = "w-full rounded-lg border border-border-default bg-white px-3 py-2 text-sm";
const shell = "mx-auto max-w-6xl px-4 py-8 sm:px-6 sm:py-12";

export default function TutorDiscoveryPage() {
  const [params, setParams] = useSearchParams();
  const [previous, setPrevious] = useState<string[]>([]);
  const subjects = useQuery({ queryKey: ["subjects"], queryFn: async () => (await api.get<Subject[]>("/subjects")).data });
  const directory = useQuery({ queryKey: ["tutors", params.toString()],
    queryFn: async () => (await api.get<Directory>("/tutors", { params })).data });

  function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const payload = new URLSearchParams();
    for (const [key, raw] of new FormData(event.currentTarget)) {
      const value = String(raw).trim();
      if (!value) continue;
      payload.set(key, key.endsWith("Price") ? String(Math.round(Number(value) * 100)) : value);
    }
    setPrevious([]);
    setParams(payload);
  }

  function page(cursor: string) {
    const next = new URLSearchParams(params);
    if (cursor) next.set("cursor", cursor);
    else next.delete("cursor");
    setParams(next);
  }

  const filters = new URLSearchParams(params);
  filters.delete("cursor");
  return <div className={shell}>
    <h1 className="mb-2 text-3xl font-bold text-navy-900 sm:text-4xl">Find a tutor</h1>
    <p className="mb-6 text-text-secondary">Explore one-on-one teaching by subject, experience and price.</p>
    <form key={filters.toString()} onSubmit={search} className="mb-7 space-y-4 rounded-2xl bg-surface-cream p-5">
      <label className="grid gap-1 text-sm font-medium">Search tutors
        <input name="q" type="search" className={control} maxLength={120} placeholder="Try a name, subject or skill" defaultValue={params.get("q") ?? ""} />
      </label>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <label className="grid gap-1 text-sm">Subject
          <select name="subject" className={control} defaultValue={params.get("subject") ?? ""} disabled={subjects.isPending || subjects.isError}>
            <option value="">All subjects</option>{subjects.data?.map(subject => <option key={subject.id} value={subject.id}>{subject.name}</option>)}
          </select>
        </label>
        <label className="grid gap-1 text-sm">Language
          <input name="language" className={control} maxLength={100} defaultValue={params.get("language") ?? ""} />
        </label>
        <label className="grid gap-1 text-sm">Minimum experience (years)
          <input name="minExperience" className={control} type="number" min={0} max={80} defaultValue={params.get("minExperience") ?? ""} />
        </label>
        {["minPrice", "maxPrice"].map((name, i) => <label key={name} className="grid gap-1 text-sm">{i === 0 ? "Minimum" : "Maximum"} hourly price (₹)
          <input name={name} className={control} type="number" min={0} max={100000} step="0.01" defaultValue={params.has(name) ? Number(params.get(name)) / 100 : ""} />
        </label>)}
        <label className="grid gap-1 text-sm">Sort by
          <select name="sort" className={control} defaultValue={params.get("sort") ?? "NAME"}>
            <option value="NAME">Name</option><option value="PRICE_ASC">Lowest price</option>
            <option value="PRICE_DESC">Highest price</option><option value="EXPERIENCE">Most experience</option>
          </select>
        </label>
      </div>
      {subjects.isError && <p role="alert" className="text-sm">Subjects are unavailable. <button type="button" className="underline" onClick={() => void subjects.refetch()}>Retry subjects</button></p>}
      <div className="flex flex-wrap items-center gap-4"><Button type="submit">Apply filters</Button>
        <button type="button" onClick={() => { setPrevious([]); setParams({}); }} className="text-sm underline">Clear filters</button></div>
    </form>
    {directory.isPending ? <PageSkeleton /> : directory.isError ? <Retry message={getApiErrorMessage(directory.error, "Couldn’t load tutors.")} retry={() => void directory.refetch()} /> :
      <>
        {directory.data.tutors.length === 0 && <p role="status" className="rounded-xl bg-surface-muted p-6">No tutors match these filters.</p>}
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {directory.data.tutors.map(tutor => <li key={tutor.id} className="flex min-w-0 flex-col rounded-2xl border border-border-default p-5 shadow-card">
            <TutorSummary tutor={tutor} />
            <Link className="mt-auto pt-4 text-sm font-semibold text-navy-900 underline underline-offset-4" to={"/tutors/" + tutor.id}>View profile <span className="sr-only">for {tutor.fullName}</span></Link>
          </li>)}
        </ul>
        <nav className="mt-6 flex flex-wrap gap-3" aria-label="Tutor results pages">
          {params.has("cursor") && <Button variant="secondary" onClick={() => { page(previous.at(-1) ?? ""); setPrevious(previous.slice(0, -1)); }}>Previous page</Button>}
          {directory.data.nextCursor && <Button onClick={() => { setPrevious([...previous, params.get("cursor") ?? ""]); page(directory.data.nextCursor!); }}>Next page</Button>}
        </nav>
      </>}
  </div>;
}

function TutorSummary({ tutor, detail = false }: { tutor: Tutor; detail?: boolean }) {
  const Title = detail ? "h1" : "h2";
  return <>
    <Title className={detail ? "break-words text-3xl font-bold text-navy-900 sm:text-4xl" : "break-words text-lg font-semibold text-navy-900"}>{tutor.fullName}</Title>
    <p className="mt-2 font-semibold">{price.format(tutor.hourlyRatePaise / 100)} / hour</p>
    <p className="mt-1 break-words text-sm text-text-secondary">{tutor.yearsExperience} years of experience · {tutor.languages}</p>
    <ul className="mt-3 flex flex-wrap gap-2">{tutor.subjects.map(subject => <li key={subject.id} className="rounded-full bg-brand-tint px-3 py-1 text-xs">{subject.name}</li>)}</ul>
  </>;
}

function Retry({ message, retry }: { message: string; retry: () => void }) {
  return <div className="rounded-xl bg-surface-muted p-5"><p role="alert" className="mb-3 text-sm text-red-700">{message}</p>
    <Button variant="secondary" onClick={retry}>Try again</Button></div>;
}

export function TutorDetailPage({ onSignIn }: { onSignIn: () => void }) {
  const { id } = useParams();
  const [anchor, setAnchor] = useState("");
  const [selection, setSelection] = useState<{ start: string; duration: number }>();
  const user = useAuthStore(state => state.user);
  const detail = useQuery({ queryKey: ["tutors", id], queryFn: async () => (await api.get<Detail>("/tutors/" + id)).data });
  const slots = useQuery({ queryKey: ["tutors", id, "slots", anchor], enabled: detail.isSuccess, staleTime: 0,
    queryFn: async () => (await api.get<Slots>("/tutors/" + id + "/slots", { params: { from: anchor || undefined, days: 7 } })).data });
  const viewerZone = Intl.DateTimeFormat().resolvedOptions().timeZone ?? "UTC";
  const [tutorTime, setTutorTime] = useState(false);
  const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short", timeZone: tutorTime && detail.data ? detail.data.timezone : viewerZone });
  return <div className={shell}>
    <Link to="/tutors" className="mb-5 inline-block text-sm font-semibold underline">Back to tutors</Link>
    {detail.isPending ? <PageSkeleton /> : detail.isError ? <Retry message={getApiErrorMessage(detail.error, "Couldn’t load this tutor.")} retry={() => void detail.refetch()} /> :
      <div className="grid items-start gap-5 md:grid-cols-2">
        <section className="min-w-0 rounded-2xl bg-surface-cream p-6">
          <TutorSummary tutor={detail.data.tutor} detail />
          {[["About", detail.data.professionalBio], ["Qualifications", detail.data.qualifications], ["Areas of expertise", detail.data.areasOfExpertise]].map(([title, value]) => value &&
            <div key={title} className="mt-6"><h2 className="mb-1 font-semibold">{title}</h2><p className="whitespace-pre-wrap break-words text-sm text-text-secondary">{value}</p></div>)}
        </section>
        <section className="min-w-0 rounded-2xl border border-border-default p-5">
          <h2 className="mb-3 text-xl font-semibold">Available teaching slots</h2>
          <p className="mb-3 text-sm text-text-secondary">Dates are searched in {detail.data.timezone}. Times are shown in {tutorTime ? detail.data.timezone : viewerZone}.</p>
          <div className="mb-4 flex flex-wrap items-end gap-3">
            <label className="grid gap-1 text-sm">Week starting
              <input className={control} type="date" value={anchor || slots.data?.from || ""} onChange={e => setAnchor(e.target.value)} />
            </label>
            <label className="flex items-center gap-2 pb-2 text-sm"><input type="checkbox" checked={tutorTime} onChange={e => setTutorTime(e.target.checked)} /> Show tutor time</label>
          </div>
          {slots.isPending ? <p role="status">Loading slots…</p> : slots.isError ? <Retry message={getApiErrorMessage(slots.error, "Couldn’t load availability.")} retry={() => void slots.refetch()} /> :
            <><p className="mb-2 text-sm">{slots.data.durationMinutes}-minute sessions</p>
              {slots.data.slots.length === 0 ? <p role="status" className="text-sm">No open slots that week. Try another date.</p> :
                <ul className="max-h-96 space-y-2 overflow-auto" aria-label="Available times">{slots.data.slots.map(slot =>
                  <li key={slot.start} className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-surface-muted p-2 text-sm">
                    <time dateTime={slot.start}>{dateTime.format(new Date(slot.start))}</time>
                    {user?.role === "STUDENT" && detail.data.tutor.subjects.length > 0 &&
                      <button type="button" className="font-semibold underline" onClick={() => setSelection({ start: slot.start, duration: slots.data.durationMinutes })}>
                        Select slot <span className="sr-only">{dateTime.format(new Date(slot.start))}</span>
                      </button>}
                  </li>)}</ul>}</>}
          {!user && <button type="button" onClick={onSignIn} className="mt-4 text-sm underline">Sign in as a student to reserve</button>}
          {selection && user?.role === "STUDENT" && <BookingReview key={user.id + selection.start + selection.duration}
            tutor={detail.data.tutor} start={selection.start} duration={selection.duration}
            displayTime={dateTime.format(new Date(selection.start))} close={() => setSelection(undefined)} />}
        </section>
      </div>}
  </div>;
}

function BookingReview({ tutor, start, duration, displayTime, close }: {
  tutor: Tutor; start: string; duration: number; displayTime: string; close: () => void;
}) {
  const [subject, setSubject] = useState(tutor.subjects[0]?.id ?? "");
  const [key, setKey] = useState(() => crypto.randomUUID());
  const query = useQueryClient();
  const navigate = useNavigate();
  const sessionPrice = Math.floor((tutor.hourlyRatePaise * duration + 30) / 60);
  const reserve = useMutation({
    mutationFn: async () => (await api.post<Booking>("/bookings", {
      tutorId: tutor.id, subjectId: subject, start, durationMinutes: duration, pricePaise: sessionPrice,
    }, { headers: { "Idempotency-Key": key } })).data,
    onSuccess: booking => {
      void query.invalidateQueries({ queryKey: ["tutors", tutor.id, "slots"] });
      void query.invalidateQueries({ queryKey: ["bookings"] });
      navigate("/bookings/" + booking.id);
    },
    onError: () => { void query.invalidateQueries({ queryKey: ["tutors", tutor.id] }); },
  });
  return <form className="mt-5 space-y-3 rounded-xl bg-surface-cream p-4" onSubmit={event => {
    event.preventDefault(); reserve.mutate();
  }}>
    <h3 className="font-semibold">Review reservation</h3>
    <p className="text-sm">{tutor.fullName} · {displayTime} · {duration} minutes</p>
    <label className="grid gap-1 text-sm">Session subject
      <select required className={control} value={subject} disabled={reserve.isPending}
        onChange={event => { setSubject(event.target.value); setKey(crypto.randomUUID()); reserve.reset(); }}>
        {tutor.subjects.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
      </select>
    </label>
    <p className="text-sm"><strong>{price.format(sessionPrice / 100)}</strong> per session. Reserving creates a temporary unpaid hold.</p>
    {reserve.isError && <p role="alert" className="text-sm text-red-700">{getApiErrorMessage(reserve.error, "Couldn’t reserve this slot. Try again.")}</p>}
    <div className="flex flex-wrap gap-2"><Button type="submit" disabled={!subject || reserve.isPending}>{reserve.isPending ? "Reserving…" : "Reserve slot"}</Button>
      <Button type="button" variant="secondary" disabled={reserve.isPending} onClick={close}>Close review</Button></div>
  </form>;
}
