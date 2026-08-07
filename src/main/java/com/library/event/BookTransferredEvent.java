package com.library.event;

import com.library.domain.BookCopy;

import java.time.Instant;

/** A copy completed a move from one branch to another. */
public record BookTransferredEvent(BookCopy copy,
                                   String fromBranchId,
                                   String toBranchId,
                                   Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Copy %s (ISBN %s) transferred from branch %s to branch %s"
                .formatted(copy.getCopyId(), copy.getIsbn(), fromBranchId, toBranchId);
    }
}
