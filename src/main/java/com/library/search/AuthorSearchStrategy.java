package com.library.search;

import com.library.domain.Book;

/** Partial, case-insensitive match against the author, so "martin" finds "Robert C. Martin". */
public class AuthorSearchStrategy implements SearchStrategy {

    public static final String NAME = "author";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean matches(Book book, String query) {
        return SearchStrategy.containsIgnoringCase(book.getAuthor(), query);
    }
}
