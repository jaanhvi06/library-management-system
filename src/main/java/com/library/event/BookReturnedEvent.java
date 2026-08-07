package com.library.event;

import com.library.domain.Loan;

import java.time.Instant;

/**
 * A copy came back to the shelf.
 *
 * <p>This is the event that drives the reservation system: the fulfilment
 * listener reacts to it by checking whether anyone is waiting for this title.</p>
 */
public record BookReturnedEvent(Loan loan, boolean wasOverdue, Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Copy %s returned by patron %s%s"
                .formatted(loan.getCopyId(), loan.getPatronId(), wasOverdue ? " (overdue)" : "");
    }
}
