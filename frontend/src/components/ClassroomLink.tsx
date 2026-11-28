import { Video } from "lucide-react";
import { Link } from "react-router-dom";
import { classroomWindow } from "@/lib/classroom";
import type { Booking } from "@/types/booking";

export function ClassroomLink({ booking, now }: { booking: Booking; now: number }) {
  const state = classroomWindow(booking, now);
  if (state === "open") return <Link to={`/sessions/${booking.id}/room`}
    className="inline-flex items-center gap-2 rounded-lg bg-navy-900 px-4 py-2.5 text-sm font-semibold text-white">
    <Video size={17} aria-hidden="true" /> Join classroom
  </Link>;
  if (state === "upcoming") return <p className="text-xs text-text-secondary">Classroom opens at lesson start.</p>;
  if (state === "ended") return <p className="text-xs text-text-secondary">Classroom closed.</p>;
  return null;
}
