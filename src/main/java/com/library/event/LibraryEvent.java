package com.library.event;

import java.time.Instant;

/**
 * Something noteworthy that happened in the library — the "subject" half of the
 * Observer pattern.
 *
 * <p>The hierarchy is {@code sealed}, which buys two things. First, the compiler
 * knows the complete set of events, so a {@code switch} over them can be checked
 * for exhaustiveness. Second, nobody outside this package can invent an event
 * type that existing listeners were never written to handle.</p>
 *
 * <p>Every implementation is a {@code record}: events are immutable facts about
 * the past, and they should be impossible to edit after publication.</p>
 */
public sealed interface LibraryEvent
        permits BookAddedEvent,
                BookUpdatedEvent,
                BookRemovedEvent,
                PatronRegisteredEvent,
                BookCheckedOutEvent,
                BookReturnedEvent,
                ReservationPlacedEvent,
                ReservationReadyEvent,
                BookTransferredEvent {

    /** When the event occurred, as reported by the caller's clock. */
    Instant occurredAt();

    /** A human-readable one-line summary, used by the audit log. */
    String description();
}
