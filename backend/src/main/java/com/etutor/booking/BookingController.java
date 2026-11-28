package com.etutor.booking;

import com.etutor.auth.security.JwtUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bookings")
@PreAuthorize("hasAnyRole('STUDENT','TUTOR')")
class BookingController {
    private final BookingService bookings;

    BookingController(BookingService bookings) { this.bookings = bookings; }

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    ResponseEntity<Booking> create(@AuthenticationPrincipal JwtUserPrincipal student,
                                   @RequestHeader("Idempotency-Key") UUID key,
                                   @Valid @RequestBody Booking.Request request) {
        var result = bookings.create(student.id(), key, request);
        return result.created() ? ResponseEntity.created(URI.create("/api/v1/bookings/" + result.booking().id()))
                .body(result.booking()) : ResponseEntity.ok(result.booking());
    }

    @GetMapping
    Booking.Page list(@AuthenticationPrincipal JwtUserPrincipal user,
                      @RequestParam(defaultValue = "false") boolean history,
                      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return bookings.list(user.id(), user.role(), history, page, size);
    }

    @GetMapping("/{id}")
    Booking get(@AuthenticationPrincipal JwtUserPrincipal user, @PathVariable UUID id) {
        return bookings.get(id, user.id());
    }

    @PostMapping("/{id}/cancel")
    Booking cancel(@AuthenticationPrincipal JwtUserPrincipal user, @PathVariable UUID id) {
        return bookings.cancel(id, user.id());
    }
}
