package com.etutor.dashboard;

import com.etutor.auth.security.JwtUserPrincipal;
import com.etutor.booking.Booking;
import com.etutor.booking.BookingService;
import com.etutor.payment.TutorCollections;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/dashboard")
class DashboardController {
    private final BookingService bookings;
    private final TutorCollections collections;

    DashboardController(BookingService bookings, TutorCollections collections) {
        this.bookings = bookings;
        this.collections = collections;
    }

    @GetMapping("/student")
    @PreAuthorize("hasRole('STUDENT')")
    Schedule student(@AuthenticationPrincipal JwtUserPrincipal actor) { return schedule(actor); }

    @GetMapping("/tutor")
    @PreAuthorize("hasRole('TUTOR')")
    TutorDashboard tutor(@AuthenticationPrincipal JwtUserPrincipal actor) {
        return new TutorDashboard(schedule(actor), collections.completedNetPaise(actor.id()));
    }

    private Schedule schedule(JwtUserPrincipal actor) {
        Instant now = Instant.now();
        var overview = bookings.overview(actor.id(), actor.role(), now);
        return new Schedule(now, overview.scheduled(), overview.recent());
    }

    record Schedule(Instant serverTime, List<Booking> scheduled, List<Booking> recent) {}
    record TutorDashboard(Schedule schedule, long completedNetPaise) {}
}
