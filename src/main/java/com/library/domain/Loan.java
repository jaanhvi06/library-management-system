package com.library.domain;

import com.library.exception.InvalidOperationException;
import com.library.support.Validate;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * The record of one copy passing into a patron's hands and (eventually) back.
 *
 * <p>Loans are never deleted on return — they are closed by stamping
 * {@link #returnedOn}. The accumulated set of closed loans <em>is</em> the
 * borrowing history, and it is what the recommendation engine reads.</p>
 */
public class Loan {

    private final String id;
    private final String copyId;
    private final String isbn;
    private final String patronId;
    private final String branchId;
    private final LocalDate checkedOutOn;
    private final LocalDate dueOn;

    private LocalDate returnedOn;

    public Loan(String id,
                String copyId,
                String isbn,
                String patronId,
                String branchId,
                LocalDate checkedOutOn,
                LocalDate dueOn) {
        this.id = Validate.notBlank(id, "id");
        this.copyId = Validate.notBlank(copyId, "copyId");
        this.isbn = Book.normaliseIsbn(isbn);
        this.patronId = Validate.notBlank(patronId, "patronId");
        this.branchId = Validate.notBlank(branchId, "branchId");
        this.checkedOutOn = Validate.notNull(checkedOutOn, "checkedOutOn");
        this.dueOn = Validate.notNull(dueOn, "dueOn");
        Validate.state(!dueOn.isBefore(checkedOutOn), "dueOn must not precede checkedOutOn");
    }

    public String getId() {
        return id;
    }

    public String getCopyId() {
        return copyId;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getPatronId() {
        return patronId;
    }

    /** @return the branch the copy was borrowed from. */
    public String getBranchId() {
        return branchId;
    }

    public LocalDate getCheckedOutOn() {
        return checkedOutOn;
    }

    public LocalDate getDueOn() {
        return dueOn;
    }

    public Optional<LocalDate> getReturnedOn() {
        return Optional.ofNullable(returnedOn);
    }

    /** @return {@code true} while the patron still holds the copy. */
    public boolean isActive() {
        return returnedOn == null;
    }

    public boolean isOverdue(LocalDate today) {
        return isActive() && today.isAfter(dueOn);
    }

    /** @return how many days past the due date, or {@code 0} if not overdue. */
    public long daysOverdue(LocalDate today) {
        return isOverdue(today) ? ChronoUnit.DAYS.between(dueOn, today) : 0L;
    }

    /** Closes the loan. Package behaviour lives here so a loan cannot be returned twice. */
    public void markReturned(LocalDate returnDate) {
        Validate.notNull(returnDate, "returnDate");
        if (!isActive()) {
            throw new InvalidOperationException("Loan " + id + " has already been returned");
        }
        Validate.state(!returnDate.isBefore(checkedOutOn),
                "returnDate must not precede the checkout date");
        this.returnedOn = returnDate;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Loan loan && id.equals(loan.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Loan %s: copy %s to patron %s, out %s, due %s%s"
                .formatted(id, copyId, patronId, checkedOutOn, dueOn,
                        isActive() ? "" : ", returned " + returnedOn);
    }
}
