package com.etutor.booking;

import com.etutor.common.exception.ConflictException;
import com.etutor.common.exception.ResourceNotFoundException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@EnableScheduling
public class BookingLifecycle {
    private final BookingRepository bookings;

    BookingLifecycle(BookingRepository bookings) { this.bookings = bookings; }

    /** Call only from the verified payment handler, within its payment/idempotency transaction. */
    @Transactional
    public void confirmVerifiedPayment(UUID id, int paidPaise) {
        if (!applyVerifiedCapture(id, paidPaise)) {
            throw new ConflictException("Booking is no longer payable or the amount does not match");
        }
    }

    @Transactional
    public boolean applyVerifiedCapture(UUID id, int paidPaise) {
        bookings.lock(id);
        return bookings.confirm(id, paidPaise);
    }

    /** Reserved for trusted session-completion processing after the session ends. */
    @Transactional
    public void completeSession(UUID id) {
        bookings.lock(id);
        if (!bookings.complete(id)) throw new ConflictException("Only an ended, confirmed session can be completed");
    }

    @Transactional
    public Booking completeForTutor(UUID id, UUID tutorId) {
        bookings.owned(id, tutorId).filter(b -> b.tutorId().equals(tutorId))
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        bookings.lock(id);
        var booking = bookings.get(id).orElseThrow();
        if (booking.status() == Booking.Status.COMPLETED) return booking;
        if (!bookings.complete(id)) throw new ConflictException("Only an ended, confirmed session can be completed");
        return bookings.get(id).orElseThrow();
    }

    @Scheduled(fixedDelayString = "${app.bookings.expiry-scan-ms:30000}")
    void expireHolds() { bookings.expireBatch(); }
}
