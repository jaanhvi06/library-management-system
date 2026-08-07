package com.library.search;

import com.library.domain.Book;

import java.util.function.Predicate;

/**
 * One way of deciding whether a catalogue record matches a query — the Strategy
 * pattern applied to search.
 *
 * <p>The alternative would be a {@code SearchService} full of {@code if
 * (searchType.equals("title")) ... else if ...} branches, which has to be edited
 * every time a new search dimension is wanted. Here, supporting "search by
 * decade" means writing one small class and registering it; no existing code is
 * touched. That is the Open/Closed principle in practice.</p>
 */
public interface SearchStrategy {

    /** Identifier used to register and look the strategy up. */
    String name();

    /** @return {@code true} if {@code book} satisfies {@code query}. */
    boolean matches(Book book, String query);

    /** Adapts this strategy to the predicate the repository expects. */
    default Predicate<Book> asPredicate(String query) {
        return book -> matches(book, query);
    }

    /** Shared, null-safe, case-insensitive substring test used by the text strategies. */
    static boolean containsIgnoringCase(String haystack, String needle) {
        if (haystack == null || needle == null) {
            return false;
        }
        return haystack.toLowerCase().contains(needle.strip().toLowerCase());
    }
}
