package com.etutor.session;

import com.etutor.auth.security.JwtUserPrincipal;
import com.etutor.booking.Booking;
import com.etutor.booking.BookingLifecycle;
import com.etutor.booking.BookingService;
import com.etutor.common.exception.ConflictException;
import com.etutor.common.exception.ResourceNotFoundException;
import com.etutor.user.Role;
import com.etutor.user.User;
import com.etutor.user.UserRepository;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sessions/{bookingId}")
@PreAuthorize("hasAnyRole('STUDENT','TUTOR')")
class ClassroomController {
    private final BookingService bookings;
    private final BookingLifecycle lifecycle;
    private final UserRepository users;
    private final VideoProvider video;

    ClassroomController(BookingService bookings, BookingLifecycle lifecycle, UserRepository users, VideoProvider video) {
        this.bookings = bookings;
        this.lifecycle = lifecycle;
        this.users = users;
        this.video = video;
    }

    @PostMapping("/join")
    ResponseEntity<VideoProvider.Access> join(@AuthenticationPrincipal JwtUserPrincipal actor, @PathVariable UUID bookingId) {
        requireActive(actor);
        var booking = bookings.get(bookingId, actor.id());
        boolean tutor = actor.role() == Role.TUTOR;
        if (!(tutor ? booking.tutorId() : booking.studentId()).equals(actor.id())) throw missing();
        Instant now = Instant.now();
        if (booking.status() != Booking.Status.CONFIRMED || booking.confirmedAt() == null) {
            throw new ConflictException("Only confirmed bookings can enter the classroom.");
        }
        if (now.isBefore(booking.start())) throw new ConflictException("The classroom opens at the scheduled start time.");
        Instant expires = now.plusSeconds(300).truncatedTo(ChronoUnit.SECONDS);
        Instant end = booking.end().truncatedTo(ChronoUnit.SECONDS);
        if (end.isBefore(expires)) expires = end;
        if (!expires.isAfter(now)) throw new ConflictException("The scheduled classroom time has ended.");
        var access = video.access(bookingId, actor.id(), tutor ? booking.tutorName() : booking.studentName(), tutor, now, expires);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(access);
    }

    @PostMapping("/complete")
    @PreAuthorize("hasRole('TUTOR')")
    Booking complete(@AuthenticationPrincipal JwtUserPrincipal actor, @PathVariable UUID bookingId) {
        requireActive(actor);
        return lifecycle.completeForTutor(bookingId, actor.id());
    }

    private void requireActive(JwtUserPrincipal actor) {
        users.findById(actor.id()).filter(User::isEnabled).filter(user -> user.getRole() == actor.role())
                .orElseThrow(() -> new AccessDeniedException("Active participant account required"));
    }

    private static ResourceNotFoundException missing() { return new ResourceNotFoundException("Booking not found"); }
}
