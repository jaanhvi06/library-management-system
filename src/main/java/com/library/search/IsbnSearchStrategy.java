package com.library.search;

import com.library.domain.Book;

/**
 * Matches on ISBN, tolerating the hyphenation humans type.
 *
 * <p>Both sides are stripped of hyphens and spaces before comparison, and a
 * prefix match is accepted so a partially-typed ISBN still narrows the list.</p>
 */
public class IsbnSearchStrategy implements SearchStrategy {

    public static final String NAME = "isbn";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean matches(Book book, String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String normalisedQuery = query.replace("-", "").replace(" ", "").toUpperCase();
        return book.getIsbn().startsWith(normalisedQuery);
    }
}
