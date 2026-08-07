package com.library.event;

import com.library.domain.Loan;

import java.time.Instant;

/** A copy left the building with a patron. */
public record BookCheckedOutEvent(Loan loan, Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Copy %s checked out to patron %s, due %s"
                .formatted(loan.getCopyId(), loan.getPatronId(), loan.getDueOn());
    }
}
