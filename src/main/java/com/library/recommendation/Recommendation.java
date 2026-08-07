package com.library.recommendation;

import com.library.domain.Book;

/**
 * A suggested title, with the score that earned it the place and a
 * human-readable justification.
 *
 * <p>The {@code reason} matters as much as the score — a recommendation a
 * librarian cannot explain to a patron is not much use at the desk.</p>
 */
public record Recommendation(Book book, double score, String reason) implements Comparable<Recommendation> {

    /** Orders strongest first, breaking ties alphabetically for stable output. */
    @Override
    public int compareTo(Recommendation other) {
        int byScore = Double.compare(other.score, this.score);
        return byScore != 0 ? byScore : this.book.getTitle().compareTo(other.book.getTitle());
    }

    @Override
    public String toString() {
        return "%-45s score %.2f — %s".formatted(book.getTitle(), score, reason);
    }
}
