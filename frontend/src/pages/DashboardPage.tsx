import { useQuery } from "@tanstack/react-query";
import { ArrowUpRight, CalendarDays, Clock3, ReceiptText, UserRound } from "lucide-react";
import { Link } from "react-router-dom";
import { ClassroomLink } from "@/components/ClassroomLink";
import { Button } from "@/components/ui/Button";
import { PageSkeleton } from "@/components/ui/Skeleton";
import { api, getApiErrorMessage } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import { bookingLabels, type Booking } from "@/types/booking";

type Schedule = { serverTime: string; scheduled: Booking[]; recent: Booking[] };
type TutorDashboard = { schedule: Schedule; completedNetPaise: number };
const date = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });
const money = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });

export default function DashboardPage() {
  const user = useAuthStore(state => state.user);
  if (!user) return null;
  if (user.role === "ADMIN") return <div className="mx-auto max-w-5xl px-4 py-12 sm:px-6">
    <h1 className="text-3xl font-bold text-navy-900">Admin dashboard</h1>
    <p className="mt-2 text-text-secondary">{user.username}</p>
  </div>;
  return <ParticipantDashboard key={user.id} owner={user.id} name={user.username} tutor={user.role === "TUTOR"} />;
}

function ParticipantDashboard({ owner, name, tutor }: { owner: string; name: string; tutor: boolean }) {
  const dashboard = useQuery({
    queryKey: ["dashboard", owner, tutor], staleTime: 0, refetchInterval: 15_000,
    queryFn: async () => tutor
      ? (await api.get<TutorDashboard>("/dashboard/tutor")).data
      : { schedule: (await api.get<Schedule>("/dashboard/student")).data, completedNetPaise: null },
  });
  const actions = [
    { to: "/profile", name: "Edit profile", icon: UserRound },
    tutor ? { to: "/availability", name: "Set availability", icon: Clock3 }
      : { to: "/tutors", name: "Find a tutor", icon: UserRound },
    { to: "/bookings", name: "All bookings", icon: CalendarDays },
    { to: "/payments", name: tutor ? "Transactions" : "Payment history", icon: ReceiptText },
  ];
  return <div className="mx-auto max-w-6xl px-4 py-8 sm:px-6 sm:py-12">
    <header className="flex flex-wrap items-center justify-between gap-5 rounded-3xl bg-surface-cream p-6 sm:p-8">
      <div className="min-w-0">
        <h1 className="text-2xl font-bold text-navy-900 sm:text-3xl">{tutor ? "Tutor dashboard" : "Student dashboard"}</h1>
        <p className="mt-2 break-words text-sm text-text-secondary">Welcome, {name}</p>
      </div>
      {dashboard.data?.completedNetPaise != null && <Link to="/payments"
        className="rounded-2xl border border-border-default bg-white px-5 py-3">
        <span className="block text-xs text-text-secondary">Completed session collections</span>
        <span className="text-xl font-bold text-navy-900">{money.format(dashboard.data.completedNetPaise / 100)}</span>
        <span className="block text-xs text-text-secondary">After processed refunds</span>
      </Link>}
    </header>
    <nav aria-label="Dashboard actions" className="my-6 grid grid-cols-2 gap-3 lg:grid-cols-4">
      {actions.map(({ to, name, icon: Icon }) => <Link key={to} to={to}
        className="flex min-h-12 items-center gap-2 rounded-xl border border-border-default bg-white p-3 text-sm font-semibold hover:bg-surface-cream">
        <Icon size={18} className="shrink-0" aria-hidden="true" /><span className="flex-1">{name}</span>
        <ArrowUpRight size={14} className="hidden shrink-0 sm:block" aria-hidden="true" />
      </Link>)}
    </nav>
    {dashboard.isPending ? <PageSkeleton /> : dashboard.isError ?
      <section className="rounded-2xl border border-border-default p-5">
        <p role="alert" className="mb-4 text-sm text-red-700">{getApiErrorMessage(dashboard.error, "Could not load your lessons.")}</p>
        <Button variant="outline" onClick={() => void dashboard.refetch()}>Try again</Button>
      </section> : <div className="grid items-start gap-6 lg:grid-cols-2">
        <Lessons title="Scheduled lessons" bookings={dashboard.data.schedule.scheduled} tutor={tutor}
          now={Date.parse(dashboard.data.schedule.serverTime)} empty="Your upcoming lessons and active holds will appear here." />
        <Lessons title="Recent bookings" bookings={dashboard.data.schedule.recent} tutor={tutor}
          now={Date.parse(dashboard.data.schedule.serverTime)} empty="You have no past bookings yet." />
      </div>}
  </div>;
}

function Lessons({ title, bookings, tutor, now, empty }: {
  title: string; bookings: Booking[]; tutor: boolean; now: number; empty: string;
}) {
  return <section className="min-w-0 rounded-2xl border border-border-default bg-white p-5 shadow-card">
    <h2 className="text-lg font-bold text-navy-900">{title}</h2>
    {bookings.length === 0 ? <p className="mt-3 text-sm text-text-secondary">{empty}</p> :
      <ul className="mt-2 divide-y divide-border-default">{bookings.map(booking => <li key={booking.id} className="py-4">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div className="min-w-0 break-words">
            <h3 className="font-semibold text-navy-900">{booking.subjectName}</h3>
            <p className="text-sm text-text-secondary">With {tutor ? booking.studentName : booking.tutorName}</p>
          </div>
          <span className="rounded-full bg-surface-cream px-3 py-1 text-xs font-semibold">{bookingLabels[booking.status]}</span>
        </div>
        <p className="mt-2 text-sm"><time dateTime={booking.start}>{date.format(new Date(booking.start))}</time> · {booking.durationMinutes} min</p>
        <div className="mt-3 flex flex-wrap items-center gap-3">
          <Link to={`/bookings/${booking.id}`} className="py-2 text-sm font-semibold underline">Booking details
            <span className="sr-only"> for {booking.subjectName} on {date.format(new Date(booking.start))}</span>
          </Link>
          <ClassroomLink booking={booking} now={now} />
        </div>
      </li>)}</ul>}
  </section>;
}
