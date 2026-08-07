package com.library.domain;

/** Lifecycle of a {@link Reservation}. */
public enum ReservationStatus {

    /** Queued — every copy is out, and the patron is waiting their turn. */
    PENDING,

    /** A copy has come back and is being held at the desk for this patron. */
    READY,

    /** The patron collected the held copy and it became a loan. */
    FULFILLED,

    /** Withdrawn by the patron or a librarian before it came up. */
    CANCELLED,

    /** The hold window elapsed without collection; the copy went back on the shelf. */
    EXPIRED;

    /** @return {@code true} if this reservation is still going somewhere. */
    public boolean isOpen() {
        return this == PENDING || this == READY;
    }
}
