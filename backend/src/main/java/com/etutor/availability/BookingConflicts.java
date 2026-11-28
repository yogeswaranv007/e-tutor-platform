package com.etutor.availability;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Booking module read boundary. Implementations return active occupied intervals, including reserved buffers. */
public interface BookingConflicts {
    List<Occupied> find(UUID tutorId, Instant from, Instant until);

    record Occupied(Instant start, Instant end) {}
}
