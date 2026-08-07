package com.library.event;

import java.time.Instant;

/** A title was withdrawn from the catalogue entirely. */
public record BookRemovedEvent(String isbn, String title, Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Book removed from catalogue: '%s' [ISBN %s]".formatted(title, isbn);
    }
}
