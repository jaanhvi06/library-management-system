package com.library.search;

import com.library.domain.Book;

/** Partial, case-insensitive match against the title. */
public class TitleSearchStrategy implements SearchStrategy {

    public static final String NAME = "title";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean matches(Book book, String query) {
        return SearchStrategy.containsIgnoringCase(book.getTitle(), query);
    }
}
