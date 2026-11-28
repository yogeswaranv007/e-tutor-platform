import { useEffect, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, Video } from "lucide-react";
import { Link, useParams } from "react-router-dom";
import { Button } from "@/components/ui/Button";
import { PageSkeleton } from "@/components/ui/Skeleton";
import { api, getApiErrorMessage } from "@/lib/api";
import { classroomWindow } from "@/lib/classroom";
import { mountConference } from "@/lib/jaas";
import { useAuthStore } from "@/stores/authStore";
import type { Booking } from "@/types/booking";

type Access = { appId: string; roomName: string; jwt: string; expiresAt: string };
type State = "ready" | "connecting" | "preview" | "joined" | "left" | "error";
const date = new Intl.DateTimeFormat(undefined, { dateStyle: "long", timeStyle: "short" });

export default function VideoSessionPage() {
  const { bookingId } = useParams();
  const user = useAuthStore(state => state.user);
  if (!user || !bookingId) return null;
  return <Classroom key={user.id + bookingId} bookingId={bookingId} owner={user.id} tutor={user.role === "TUTOR"} />;
}

function Classroom({ bookingId, owner, tutor }: { bookingId: string; owner: string; tutor: boolean }) {
  const booking = useQuery({
    queryKey: ["bookings", owner, bookingId], staleTime: 0,
    queryFn: async () => (await api.get<Booking>(`/bookings/${bookingId}`)).data,
  });
  const host = useRef<HTMLDivElement>(null);
  const connection = useRef<AbortController | null>(null);
  const [now, setNow] = useState(Date.now);
  const [state, setState] = useState<State>("ready");
  const [error, setError] = useState("");
  const [feedback, setFeedback] = useState("");
  const lesson = booking.data;
  const windowState = lesson && classroomWindow(lesson, now);
  const active = state === "connecting" || state === "preview" || state === "joined";

  useEffect(() => {
    const tick = window.setInterval(() => setNow(Date.now()), 1_000);
    return () => { window.clearInterval(tick); connection.current?.abort(); };
  }, []);

  useEffect(() => {
    if (!lesson || !active) return;
    const timeout = window.setTimeout(() => {
      connection.current?.abort();
      setState("left");
      setFeedback("The scheduled lesson time ended.");
    }, Math.max(0, Date.parse(lesson.end) - Date.now()));
    return () => window.clearTimeout(timeout);
  }, [active, lesson]);

  function leave(message: string) {
    connection.current?.abort();
    connection.current = null;
    setState("left");
    setFeedback(message);
  }

  async function join() {
    connection.current?.abort();
    const attempt = new AbortController();
    connection.current = attempt;
    setState("connecting");
    setError("");
    setFeedback("");
    const timeout = window.setTimeout(() => {
      attempt.abort();
      setState("error");
      setError("Video connection timed out. Try joining again.");
    }, 20_000);
    attempt.signal.addEventListener("abort", () => window.clearTimeout(timeout), { once: true });
    try {
      const { data } = await api.post<Access>(`/sessions/${bookingId}/join`, null, { signal: attempt.signal });
      if (attempt.signal.aborted || !host.current) return;
      const conference = await mountConference(data, host.current, attempt.signal);
      if (!conference || attempt.signal.aborted) return;
      const previewTimeout = window.setTimeout(() => {
        attempt.abort();
        setState("error");
        setError("The pre-join page expired. Select Join again to reconnect.");
      }, Math.max(0, Date.parse(data.expiresAt) - Date.now()));
      attempt.signal.addEventListener("abort", () => window.clearTimeout(previewTimeout), { once: true });
      setState("preview");
      conference.addListener("videoConferenceJoined", () => {
        window.clearTimeout(previewTimeout);
        setState("joined");
      });
      conference.addListener("readyToClose", () => leave("You left the classroom."));
    } catch (err) {
      if (!attempt.signal.aborted) {
        attempt.abort();
        setState("error");
        setError(getApiErrorMessage(err, "Could not connect to video. Try joining again."));
      }
    } finally {
      window.clearTimeout(timeout);
    }
  }

  return <section className="mx-auto max-w-6xl px-4 py-6 sm:px-6 sm:py-10">
    <Link to={`/bookings/${bookingId}`} className="mb-5 inline-flex items-center gap-2 text-sm font-semibold underline">
      <ArrowLeft size={16} aria-hidden="true" /> Booking details
    </Link>
    <h1 className="text-2xl font-bold text-navy-900 sm:text-3xl">Live classroom</h1>
    {booking.isPending ? <PageSkeleton /> : booking.isError && !active ? <div className="mt-5 rounded-xl border border-border-default p-5">
      <p role="alert" className="mb-3 text-sm text-red-700">{getApiErrorMessage(booking.error, "Could not load this booking.")}</p>
      <Button variant="outline" onClick={() => void booking.refetch()}>Try again</Button>
    </div> : lesson && <>
      <p className="my-2 break-words text-text-secondary">{lesson.subjectName} with {tutor ? lesson.studentName : lesson.tutorName}</p>
      <p className="text-sm">{date.format(new Date(lesson.start))} · {lesson.durationMinutes} minutes</p>
      <div className="mt-5 overflow-hidden rounded-2xl border border-border-default bg-surface-cream">
        <div ref={host} className={state === "preview" || state === "joined" ? "h-[min(72dvh,44rem)] min-h-80 w-full" : "hidden"} />
        {!active && <div className="flex min-h-64 flex-col items-center justify-center gap-4 px-5 py-8 text-center">
          <Video size={36} className="text-navy-900" aria-hidden="true" />
          {windowState === "upcoming" && <p>The classroom opens at the scheduled start time.</p>}
          {windowState === "ended" && <p>The scheduled classroom time has ended.</p>}
          {windowState === "closed" && <p>Classroom access is available for confirmed bookings.</p>}
          {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
          {windowState === "open" && <Button onClick={() => void join()}>{state === "ready" ? "Join video" : "Join again"}</Button>}
        </div>}
        {state === "connecting" && <p role="status" className="p-8">Connecting to the classroom…</p>}
      </div>
      {active && <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
        {state === "preview" && <p role="status" className="text-sm">Use the video controls to check your camera and microphone and enter the lesson.</p>}
        {state === "joined" && <p role="status" className="text-sm">You joined the lesson.</p>}
        <Button variant="outline" onClick={() => leave("You left the classroom.")}>Leave classroom</Button>
      </div>}
      {feedback && <p role="status" className="mt-4 text-sm">{feedback}</p>}
    </>}
  </section>;
}
