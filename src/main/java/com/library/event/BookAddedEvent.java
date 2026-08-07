package com.library.event;

import com.library.domain.Book;

import java.time.Instant;

/** A new title joined the catalogue. */
public record BookAddedEvent(Book book, Instant occurredAt) implements LibraryEvent {

    @Override
    public String description() {
        return "Book added to catalogue: " + book;
    }
}
