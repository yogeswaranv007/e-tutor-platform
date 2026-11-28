export function classroomWindow(booking: { status: string; start: string; end: string }, now: number) {
  if (booking.status !== "CONFIRMED") return "closed";
  if (now < Date.parse(booking.start)) return "upcoming";
  return now < Date.parse(booking.end) ? "open" : "ended";
}
