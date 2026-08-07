package com.library.domain;

import com.library.exception.InvalidOperationException;
import com.library.support.Validate;

import java.util.Objects;
import java.util.Optional;

/**
 * A single physical item on a shelf — one of possibly many copies of a {@link Book}.
 *
 * <p>This is the entity the lending, reservation and transfer processes actually
 * manipulate. It owns its own state machine, and every transition is a method
 * that refuses illegal moves. Encapsulating the rules here (rather than letting
 * services assign {@code status} freely) means no caller can leave a copy in a
 * nonsensical state such as "on loan at a branch it was never sent to".</p>
 */
public class BookCopy {

    private final String copyId;
    private final String isbn;

    private String branchId;
    private CopyStatus status;
    private String heldForPatronId;

    public BookCopy(String copyId, String isbn, String branchId) {
        this.copyId = Validate.notBlank(copyId, "copyId");
        this.isbn = Book.normaliseIsbn(isbn);
        this.branchId = Validate.notBlank(branchId, "branchId");
        this.status = CopyStatus.AVAILABLE;
    }

    public String getCopyId() {
        return copyId;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getBranchId() {
        return branchId;
    }

    public CopyStatus getStatus() {
        return status;
    }

    /** @return the patron this copy is being held for, when it is {@link CopyStatus#ON_HOLD}. */
    public Optional<String> getHeldForPatronId() {
        return Optional.ofNullable(heldForPatronId);
    }

    /**
     * @return {@code true} when the given patron may borrow this copy — either it
     *         is freely available, or it is on hold and they are the holder.
     */
    public boolean isBorrowableBy(String patronId) {
        return status.isLendable()
                || (status == CopyStatus.ON_HOLD && Objects.equals(heldForPatronId, patronId));
    }

    /** Marks the copy as lent out. */
    public void checkOut(String patronId) {
        Validate.notBlank(patronId, "patronId");
        if (!isBorrowableBy(patronId)) {
            throw new InvalidOperationException(
                    "Copy %s cannot be lent to patron %s — it is %s"
                            .formatted(copyId, patronId, status.getLabel().toLowerCase()));
        }
        this.status = CopyStatus.ON_LOAN;
        this.heldForPatronId = null;
    }

    /** Returns the copy to the shelf of whichever branch it is currently attached to. */
    public void returnToShelf() {
        if (status != CopyStatus.ON_LOAN) {
            throw new InvalidOperationException(
                    "Copy %s is not on loan, so it cannot be returned (it is %s)"
                            .formatted(copyId, status.getLabel().toLowerCase()));
        }
        this.status = CopyStatus.AVAILABLE;
    }

    /** Sets the copy aside for the patron whose reservation has just come up. */
    public void placeOnHold(String patronId) {
        Validate.notBlank(patronId, "patronId");
        if (status != CopyStatus.AVAILABLE) {
            throw new InvalidOperationException(
                    "Only an available copy can be placed on hold, but %s is %s"
                            .formatted(copyId, status.getLabel().toLowerCase()));
        }
        this.status = CopyStatus.ON_HOLD;
        this.heldForPatronId = patronId;
    }

    /** Releases an expired or cancelled hold back onto the shelf. */
    public void releaseHold() {
        if (status != CopyStatus.ON_HOLD) {
            throw new InvalidOperationException(
                    "Copy %s is not on hold".formatted(copyId));
        }
        this.status = CopyStatus.AVAILABLE;
        this.heldForPatronId = null;
    }

    /** Begins a branch-to-branch transfer; the copy leaves the lending pool. */
    public void beginTransfer() {
        if (status != CopyStatus.AVAILABLE) {
            throw new InvalidOperationException(
                    "Only an available copy can be transferred, but %s is %s"
                            .formatted(copyId, status.getLabel().toLowerCase()));
        }
        this.status = CopyStatus.IN_TRANSIT;
    }

    /** Completes a transfer: the copy joins the destination branch's shelf. */
    public void completeTransfer(String destinationBranchId) {
        if (status != CopyStatus.IN_TRANSIT) {
            throw new InvalidOperationException(
                    "Copy %s is not in transit".formatted(copyId));
        }
        this.branchId = Validate.notBlank(destinationBranchId, "destinationBranchId");
        this.status = CopyStatus.AVAILABLE;
    }

    /**
     * Retires the copy — damaged, lost, or weeded from the collection.
     *
     * <p>Only a copy nobody is currently counting on may be retired. Withdrawing
     * one that is on loan, in transit, or being held for a reservation would
     * strand whoever is waiting on it: the reservation would stay {@code READY}
     * against a copy that can never be collected, and nothing would push it back
     * to the next patron in the queue. Release the hold (cancel the reservation)
     * or book the copy in first, then withdraw it.</p>
     */
    public void withdraw() {
        if (status != CopyStatus.AVAILABLE && status != CopyStatus.WITHDRAWN) {
            throw new InvalidOperationException(
                    "Copy %s cannot be withdrawn while it is %s — it has to come back to the shelf first"
                            .formatted(copyId, status.getLabel().toLowerCase()));
        }
        this.status = CopyStatus.WITHDRAWN;
        this.heldForPatronId = null;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof BookCopy copy && copyId.equals(copy.copyId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(copyId);
    }

    @Override
    public String toString() {
        return "Copy %s of ISBN %s at branch %s — %s"
                .formatted(copyId, isbn, branchId, status.getLabel());
    }
}
