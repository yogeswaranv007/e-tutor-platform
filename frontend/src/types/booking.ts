export type Booking = {
  id: string; studentId: string; tutorId: string; studentName: string; tutorName: string;
  subjectName: string; timezone: string; start: string; end: string; durationMinutes: number;
  pricePaise: number; createdAt: string; expiresAt: string; cancelledAt: string | null;
  confirmedAt: string | null; completedAt: string | null;
  status: "PENDING_PAYMENT" | "CONFIRMED" | "CANCELLED" | "EXPIRED" | "COMPLETED";
};

export const bookingLabels: Record<Booking["status"], string> = {
  PENDING_PAYMENT: "Pending payment", CONFIRMED: "Confirmed", CANCELLED: "Cancelled",
  EXPIRED: "Expired", COMPLETED: "Completed",
};
