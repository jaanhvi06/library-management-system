package com.library.service;

import com.library.domain.Book;

import java.util.Map;

/**
 * A read-only snapshot of where the copies of one title are and what they are doing.
 *
 * <p>This is the shape the inventory report is built from. It is a separate type
 * rather than a bag of loose numbers so that callers cannot accidentally pair a
 * title with another title's counts.</p>
 *
 * @param availableByBranch branch id to the number of copies free to lend there
 */
public record TitleAvailability(Book book,
                                int totalCopies,
                                int available,
                                int onLoan,
                                int onHold,
                                int inTransit,
                                Map<String, Integer> availableByBranch) {

    public TitleAvailability {
        availableByBranch = Map.copyOf(availableByBranch);
    }

    /** @return {@code true} if a patron could walk out with this title right now. */
    public boolean isAvailableSomewhere() {
        return available > 0;
    }

    @Override
    public String toString() {
        return "%-42s total %2d | available %2d | on loan %2d | on hold %2d | in transit %2d"
                .formatted(truncate(book.getTitle()), totalCopies, available, onLoan, onHold, inTransit);
    }

    private static String truncate(String title) {
        return title.length() <= 42 ? title : title.substring(0, 39) + "...";
    }
}
