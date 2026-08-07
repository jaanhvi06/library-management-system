package com.library.search;

import com.library.domain.Book;

/** Matches a book whose genre set contains the queried genre. */
public class GenreSearchStrategy implements SearchStrategy {

    public static final String NAME = "genre";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean matches(Book book, String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        return book.getGenres().contains(query.strip().toLowerCase());
    }
}
