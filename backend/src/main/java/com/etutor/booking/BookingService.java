package com.etutor.booking;

import com.etutor.availability.AvailabilityService;
import com.etutor.common.exception.*;
import com.etutor.common.ratelimit.RateLimiter;
import com.etutor.user.Role;
import com.etutor.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class BookingService {
    private final BookingRepository bookings;
    private final UserRepository users;
    private final AvailabilityService availability;
    private final JdbcClient sql;
    private final Duration holdDuration;
    private final RateLimiter rateLimiter;

    BookingService(BookingRepository bookings, UserRepository users, AvailabilityService availability, JdbcClient sql,
                   RateLimiter rateLimiter,
                   @Value("${app.bookings.hold-minutes:10}") int holdMinutes) {
        if (holdMinutes < 1 || holdMinutes > 60) throw new IllegalArgumentException("Booking hold must be 1–60 minutes");
        this.bookings = bookings;
        this.users = users;
        this.availability = availability;
        this.sql = sql;
        this.holdDuration = Duration.ofMinutes(holdMinutes);
        this.rateLimiter = rateLimiter;
    }

    @Transactional
    public Creation create(UUID student, UUID key, Booking.Request request) {
        if (student.equals(request.tutorId())) throw new BadRequestException("You cannot reserve your own session");
        var account = users.findLockedById(student).filter(user -> user.isEnabled() && user.getRole() == Role.STUDENT)
                .orElseThrow(() -> new UnauthorizedException("Active student account required"));
        var replay = bookings.replay(student, key);
        if (replay.isPresent()) {
            Booking old = replay.get();
            if (!old.tutorId().equals(request.tutorId()) || !old.subjectId().equals(request.subjectId())
                    || !old.start().equals(request.start()) || old.durationMinutes() != request.durationMinutes()
                    || old.pricePaise() != request.pricePaise()) {
                throw new ConflictException("This request key was already used for a different reservation");
            }
            return new Creation(old, false);
        }
        if (!rateLimiter.tryConsume("booking:create:" + student, 20, Duration.ofMinutes(1))) {
            throw new TooManyRequestsException("Too many reservation attempts. Try again in a minute.");
        }
        UUID tutor = request.tutorId();
        users.findLockedById(tutor).filter(user -> user.isEnabled() && user.getRole() == Role.TUTOR)
                .orElseThrow(() -> new ResourceNotFoundException("Tutor not found"));
        var quote = sql.sql("""
                SELECT p.full_name, p.hourly_rate_paise, s.name
                FROM tutor_profiles p JOIN tutor_subjects ts ON ts.tutor_profile_id = p.id
                JOIN subjects s ON s.id = ts.subject_id
                WHERE p.user_id = ? AND s.id = ? AND s.active
                """).params(tutor, request.subjectId()).query((r, i) -> new Quote(r.getString(1), r.getInt(2), r.getString(3)))
                .optional().orElseThrow(() -> new BadRequestException("Choose an active subject taught by this tutor"));
        bookings.expireRelevant(student, tutor);
        var slot = availability.requireSlot(tutor, request.start());
        if (slot.durationMinutes() != request.durationMinutes()
                || sessionPrice(quote.hourlyRate(), slot.durationMinutes()) != request.pricePaise()) {
            throw new ConflictException("The duration or price changed. Reload the tutor profile and try again.");
        }
        String studentName = sql.sql("SELECT full_name FROM student_profiles WHERE user_id = ?")
                .param(student).query(String.class).optional().orElse(account.getUsername());
        Instant now = sql.sql("SELECT clock_timestamp()").query(java.time.OffsetDateTime.class).single().toInstant();
        Instant expires = now.plus(holdDuration);
        if (expires.isAfter(request.start())) expires = request.start();
        if (!expires.isAfter(now)) throw new ConflictException("This slot has already started");
        var booking = new Booking(UUID.randomUUID(), student, tutor, request.subjectId(), studentName, quote.tutorName(),
                quote.subjectName(), slot.timezone(), request.start(), slot.end(), slot.durationMinutes(), request.pricePaise(),
                now, expires, Booking.Status.PENDING_PAYMENT, null, null, null, null);
        bookings.insert(booking, slot.end().plus(Duration.ofMinutes(slot.bufferMinutes())), key);
        return new Creation(bookings.get(booking.id()).orElseThrow(), true);
    }

    static int sessionPrice(int hourlyRate, int minutes) {
        return Math.toIntExact((hourlyRate * (long) minutes + 30) / 60);
    }

    public Booking get(UUID id, UUID actor) {
        return bookings.owned(id, actor).orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    @Transactional(readOnly = true)
    public Booking.Page list(UUID actor, Role role, boolean history, int page, int size) {
        if (page < 0 || size < 1 || size > 50) throw new BadRequestException("Invalid booking page or size");
        return bookings.list(actor, role == Role.TUTOR, history, page, size);
    }

    @Transactional(readOnly = true)
    public Overview overview(UUID actor, Role role, Instant now) {
        boolean tutor = role == Role.TUTOR;
        return new Overview(bookings.dashboard(actor, tutor, now, false), bookings.dashboard(actor, tutor, now, true));
    }

    @Transactional
    public Booking cancel(UUID id, UUID actor) {
        get(id, actor);
        bookings.lock(id);
        if (!bookings.cancel(id, actor)) throw new ConflictException("This booking can no longer be cancelled");
        return get(id, actor);
    }

    public record Creation(Booking booking, boolean created) {}
    public record Overview(java.util.List<Booking> scheduled, java.util.List<Booking> recent) {}
    private record Quote(String tutorName, int hourlyRate, String subjectName) {}
}
