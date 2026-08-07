package com.library.event;

import com.library.domain.Book;

import java.time.Instant;

/** A catalogue record was corrected or enriched. */
public record BookUpdatedEvent(Book previous, Book current, Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Book updated: '%s' -> '%s' [ISBN %s]"
                .formatted(previous.getTitle(), current.getTitle(), current.getIsbn());
    }
}
