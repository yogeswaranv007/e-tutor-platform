import { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api, getApiErrorMessage } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import { Button } from "@/components/ui/Button";
import { PageSkeleton } from "@/components/ui/Skeleton";

type Window = { startMinute: number; endMinute: number };
type Day = { windows: Window[] };
type Schedule = {
  timezone: string; revision: number; durationMinutes: number; bufferMinutes: number;
  weekly: (Day & { weekday: number })[]; exceptions: (Day & { date: string })[];
};
const endpoint = "/tutor/availability";
const weekdays = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];
const control = "rounded-lg border border-border-default bg-white px-3 py-2 text-sm";
const panel = "rounded-2xl bg-white p-5 shadow-card sm:p-7";
const time = (minute: number) => [Math.floor(minute / 60), minute % 60].map(n => String(n).padStart(2, "0")).join(":");
function minutes(value: string) {
  const [hour, minute] = value.split(":").map(Number);
  return hour * 60 + minute;
}

export default function TutorAvailabilityPage() {
  const user = useAuthStore(s => s.user);
  const schedule = useQuery({ queryKey: ["availability", user?.id], staleTime: 0, refetchOnWindowFocus: false,
    queryFn: async () => (await api.get<Schedule>(endpoint)).data });
  if (schedule.isPending) return <PageSkeleton />;
  if (schedule.isError) return <div className="mx-auto max-w-4xl p-8">
    <h1 className="text-3xl font-bold">Teaching availability</h1>
    <p role="alert" className="my-4">{getApiErrorMessage(schedule.error, "Couldn’t load your schedule.")}</p>
    <div className="flex flex-wrap items-center gap-4"><Button onClick={() => void schedule.refetch()}>Try again</Button>
      <Link className="underline" to="/profile">Open your tutor profile</Link></div>
  </div>;
  return <Editor key={user?.id} initial={schedule.data} reload={async () => (await schedule.refetch()).data} />;
}

function Editor({ initial, reload }: { initial: Schedule; reload: () => Promise<Schedule | undefined> }) {
  const [draft, setDraft] = useState(initial);
  const [date, setDate] = useState("");
  const [dateError, setDateError] = useState("");
  const save = useMutation({
    mutationFn: async () => (await api.put<Schedule>(endpoint, draft)).data,
    onSuccess: setDraft,
  });
  function edit(next: Schedule) {
    save.reset();
    setDraft(next);
  }
  function setWeekday(weekday: number, windows: Window[]) {
    const weekly = draft.weekly.filter(day => day.weekday !== weekday);
    if (windows.length) weekly.push({ weekday, windows });
    edit({ ...draft, weekly });
  }
  function addDate() {
    if (!date || draft.exceptions.some(day => day.date === date)) {
      setDateError(date ? "This date already has an exception." : "Choose a date first.");
      return;
    }
    edit({ ...draft, exceptions: [...draft.exceptions, { date, windows: [] }].sort((a, b) => a.date.localeCompare(b.date)) });
    setDate("");
    setDateError("");
  }
  return <div className="bg-surface-cream px-4 py-8 sm:px-6 sm:py-12">
    <form className="mx-auto max-w-4xl space-y-5" onSubmit={e => { e.preventDefault(); save.mutate(); }}>
      <Link to="/dashboard" className="text-sm font-semibold text-navy-900 underline">Back to dashboard</Link>
      <h1 className="text-3xl font-bold text-navy-900 sm:text-4xl">Teaching availability</h1>
      <p>All hours use <strong>{draft.timezone}</strong>. <Link className="underline" to="/profile">Edit profile timezone</Link></p>
      <fieldset disabled={save.isPending} className="min-w-0 space-y-5">
        <section className={panel}>
          <h2 className="mb-4 text-lg font-semibold">Session settings</h2>
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="grid gap-2 text-sm">Session length (minutes)
              <input className={control} type="number" required min={15} max={120} value={draft.durationMinutes || ""}
                onChange={e => edit({ ...draft, durationMinutes: Number(e.target.value) })} />
            </label>
            <label className="grid gap-2 text-sm">Break between sessions (minutes)
              <input className={control} type="number" required min={0} max={60} value={draft.bufferMinutes}
                onChange={e => edit({ ...draft, bufferMinutes: Number(e.target.value) })} />
            </label>
          </div>
        </section>
        <section className={panel}>
          <h2 className="mb-2 text-lg font-semibold">Weekly hours</h2>
          {weekdays.map((name, index) => <WindowEditor key={name} name={name}
            windows={draft.weekly.find(day => day.weekday === index + 1)?.windows ?? []}
            change={windows => setWeekday(index + 1, windows)} />)}
        </section>
        <section className={panel}>
          <h2 className="text-lg font-semibold">Date exceptions</h2>
          <p className="my-2 text-sm text-text-secondary">An exception replaces weekly hours for that date. Leave it without windows to close the day.</p>
          <div className="my-4 flex flex-wrap items-end gap-3">
            <label className="grid gap-2 text-sm">Exception date
              <input type="date" className={control} value={date} onChange={e => { setDate(e.target.value); setDateError(""); }} />
            </label>
            <Button type="button" variant="secondary" onClick={addDate}>Add exception</Button>
          </div>
          {dateError && <p role="alert" className="text-sm text-red-700">{dateError}</p>}
          {draft.exceptions.length === 0 && <p className="text-sm text-text-secondary">No exceptions added.</p>}
          {draft.exceptions.map(day => <WindowEditor key={day.date} name={day.date} windows={day.windows}
            change={windows => edit({ ...draft, exceptions: draft.exceptions.map(item => item.date === day.date ? { ...item, windows } : item) })}
            remove={() => edit({ ...draft, exceptions: draft.exceptions.filter(item => item.date !== day.date) })} />)}
        </section>
      </fieldset>
      <Button type="submit" disabled={save.isPending}>{save.isPending ? "Saving…" : "Save schedule"}</Button>
      {save.isSuccess && <p role="status">Schedule saved.</p>}
      {save.isError && <div><p role="alert" className="text-sm text-red-700">{getApiErrorMessage(save.error, "Couldn’t save the schedule.")}</p>
        <button type="button" className="mt-2 text-sm underline" onClick={async () => { const fresh = await reload(); if (fresh) edit(fresh); }}>Discard edits and reload</button>
      </div>}
    </form>
  </div>;
}

function WindowEditor({ name, windows, change, remove }: {
  name: string; windows: Window[]; change: (windows: Window[]) => void; remove?: () => void;
}) {
  function update(index: number, value: Partial<Window>) {
    change(windows.map((item, i) => i === index ? { ...item, ...value } : item));
  }
  function add() {
    const last = Math.max(0, ...windows.map(window => window.endMinute));
    const start = windows.length ? Math.min(last, 1380) : 540;
    change([...windows, { startMinute: start, endMinute: start + 60 }]);
  }
  return <div className="space-y-2 border-b border-border-default py-3 last:border-0">
    <div className="flex flex-wrap items-center justify-between gap-2">
      <h3 className="font-medium">{name}{windows.length ? "" : " · Unavailable"}</h3>
      <div className="flex gap-3">
        <button className="text-sm underline disabled:opacity-50" disabled={windows.length >= 12} type="button" onClick={add}>Add window <span className="sr-only">for {name}</span></button>
        {remove && <button className="text-sm text-red-700 underline" type="button" onClick={remove}>Remove exception <span className="sr-only">for {name}</span></button>}
      </div>
    </div>
    {windows.map((window, index) => <div key={index} className="flex flex-wrap items-end gap-2">
      <label className="grid gap-1 text-xs">Start <span className="sr-only">{name} window {index + 1}</span>
        <input type="time" required className={control} value={time(window.startMinute)} onChange={e => { if (e.target.value) update(index, { startMinute: minutes(e.target.value) }); }} />
      </label>
      <label className="grid gap-1 text-xs">End <span className="sr-only">{name} window {index + 1}</span>
        {window.endMinute === 1440 ? <span className={control}>24:00</span> : <input type="time" required className={control} value={time(window.endMinute)} onChange={e => { if (e.target.value) update(index, { endMinute: minutes(e.target.value) }); }} />}
      </label>
      <button type="button" className="px-2 py-2 text-xs underline" onClick={() => update(index, { endMinute: window.endMinute === 1440 ? 1380 : 1440 })}>{window.endMinute === 1440 ? "Set end time" : "End at midnight"}</button>
      <button type="button" className="px-2 py-2 text-xs text-red-700 underline" onClick={() => change(windows.filter((_, i) => i !== index))}>Remove <span className="sr-only">{name} window {index + 1}</span></button>
    </div>)}
  </div>;
}
