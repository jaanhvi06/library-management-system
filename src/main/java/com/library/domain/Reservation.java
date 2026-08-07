package com.library.domain;

import com.library.exception.InvalidOperationException;
import com.library.support.Validate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * A patron's claim on the next available copy of a title.
 *
 * <p>Reservations are placed against an <em>ISBN</em> rather than a specific
 * copy — the patron wants the book, not a particular lump of paper. Only when a
 * copy comes back does the reservation get bound to one, at which point it moves
 * to {@link ReservationStatus#READY} and the patron is notified.</p>
 *
 * <p>{@link #placedAt} is what gives the waiting list its fairness: the queue is
 * served strictly first-come, first-served.</p>
 */
public class Reservation {

    private final String id;
    private final String isbn;
    private final String patronId;
    private final String branchId;
    private final Instant placedAt;

    private ReservationStatus status = ReservationStatus.PENDING;
    private String assignedCopyId;
    private LocalDate holdExpiresOn;

    public Reservation(String id, String isbn, String patronId, String branchId, Instant placedAt) {
        this.id = Validate.notBlank(id, "id");
        this.isbn = Book.normaliseIsbn(isbn);
        this.patronId = Validate.notBlank(patronId, "patronId");
        this.branchId = Validate.notBlank(branchId, "branchId");
        this.placedAt = Validate.notNull(placedAt, "placedAt");
    }

    public String getId() {
        return id;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getPatronId() {
        return patronId;
    }

    /** @return the branch the patron wants to collect from. */
    public String getBranchId() {
        return branchId;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Optional<String> getAssignedCopyId() {
        return Optional.ofNullable(assignedCopyId);
    }

    public Optional<LocalDate> getHoldExpiresOn() {
        return Optional.ofNullable(holdExpiresOn);
    }

    /** Binds a returned copy to this reservation and starts the collection window. */
    public void markReady(String copyId, LocalDate expiresOn) {
        if (status != ReservationStatus.PENDING) {
            throw new InvalidOperationException(
                    "Only a pending reservation can become ready, but %s is %s".formatted(id, status));
        }
        this.assignedCopyId = Validate.notBlank(copyId, "copyId");
        this.holdExpiresOn = Validate.notNull(expiresOn, "expiresOn");
        this.status = ReservationStatus.READY;
    }

    /** The patron collected the copy. */
    public void markFulfilled() {
        if (status != ReservationStatus.READY) {
            throw new InvalidOperationException(
                    "Only a ready reservation can be fulfilled, but %s is %s".formatted(id, status));
        }
        this.status = ReservationStatus.FULFILLED;
    }

    public void cancel() {
        if (!status.isOpen()) {
            throw new InvalidOperationException(
                    "Reservation %s is already %s and cannot be cancelled".formatted(id, status));
        }
        this.status = ReservationStatus.CANCELLED;
    }

    /** The collection window elapsed without the patron turning up. */
    public void expire() {
        if (status != ReservationStatus.READY) {
            throw new InvalidOperationException(
                    "Only a ready reservation can expire, but %s is %s".formatted(id, status));
        }
        this.status = ReservationStatus.EXPIRED;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Reservation reservation && id.equals(reservation.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Reservation %s: patron %s waiting on ISBN %s at %s — %s"
                .formatted(id, patronId, isbn, branchId, status);
    }
}
