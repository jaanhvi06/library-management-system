package com.library.event;

import com.library.domain.Reservation;

import java.time.Instant;

/** A patron joined the waiting list for a title whose copies are all out. */
public record ReservationPlacedEvent(Reservation reservation, int queuePosition, Instant occurredAt)
        implements LibraryEvent {

    @Override
    public String description() {
        return "Reservation %s placed by patron %s for ISBN %s (position %d in queue)"
                .formatted(reservation.getId(), reservation.getPatronId(),
                        reservation.getIsbn(), queuePosition);
    }
}
