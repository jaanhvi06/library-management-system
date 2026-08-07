package com.library.event;

import com.library.domain.Reservation;

import java.time.Instant;

/**
 * A reserved title became available and is being held at the desk.
 *
 * <p>The notification listener observes this event and tells the patron their
 * book is waiting — the notification requirement of the reservation system.</p>
 *
 * @param collectionBranchId where the copy is actually being held. This need not
 *                           be the branch the patron reserved at: the waiting
 *                           list is served strictly in order, so whichever branch
 *                           the copy came back to is where it waits.
 */
public record ReservationReadyEvent(Reservation reservation,
                                    String copyId,
                                    String collectionBranchId,
                                    Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Reservation %s is ready: copy %s held for patron %s at branch %s until %s"
                .formatted(reservation.getId(), copyId, reservation.getPatronId(), collectionBranchId,
                        reservation.getHoldExpiresOn().map(Object::toString).orElse("n/a"));
    }
}
