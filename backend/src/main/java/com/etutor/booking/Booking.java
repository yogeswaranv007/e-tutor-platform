package com.etutor.booking;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Booking(UUID id, UUID studentId, UUID tutorId, UUID subjectId,
                      String studentName, String tutorName, String subjectName, String timezone,
                      Instant start, Instant end, int durationMinutes, int pricePaise,
                      Instant createdAt, Instant expiresAt, Status status,
                      Instant confirmedAt, Instant cancelledAt, UUID cancelledBy, Instant completedAt) {
    public enum Status { PENDING_PAYMENT, CONFIRMED, CANCELLED, EXPIRED, COMPLETED }
    public record Request(@NotNull UUID tutorId, @NotNull UUID subjectId, @NotNull Instant start,
                          @Positive int durationMinutes, @Positive int pricePaise) {}
    public record Page(List<Booking> bookings, long total, int page, int size) {}
}
