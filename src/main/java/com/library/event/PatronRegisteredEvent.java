package com.library.event;

import com.library.domain.Patron;

import java.time.Instant;

/** A new member joined the library. */
public record PatronRegisteredEvent(Patron patron, Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Patron registered: " + patron;
    }
}
