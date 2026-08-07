package com.library.domain;

import com.library.exception.ValidationException;
import com.library.support.Validate;

import java.time.Clock;
import java.time.Year;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * An immutable bibliographic record — the <em>title</em>, not a physical item.
 *
 * <p>A {@code Book} answers "what work is this?" (title, author, year, genres).
 * The physical items that patrons actually carry home are {@link BookCopy}
 * instances, each of which points back at a {@code Book} through its ISBN.
 * Keeping the two apart is what lets the library hold six copies of one title,
 * spread them across branches, and lend them independently.</p>
 *
 * <p>Immutability is deliberate: a catalogue record shared across branches,
 * loans and search indexes must not be mutated behind the back of whoever is
 * holding a reference. Edits go through {@link #toBuilder()}, which produces a
 * modified copy, and the catalogue then stores that replacement.</p>
 */
public final class Book {

    /** Gutenberg printed the first movable-type book around 1450. */
    private static final int EARLIEST_PUBLICATION_YEAR = 1450;

    private final String isbn;
    private final String title;
    private final String author;
    private final int publicationYear;
    private final Set<String> genres;

    private Book(Builder builder) {
        this.isbn = builder.isbn;
        this.title = builder.title;
        this.author = builder.author;
        this.publicationYear = builder.publicationYear;
        this.genres = Collections.unmodifiableSet(new LinkedHashSet<>(builder.genres));
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Starts a builder pre-populated with this book's state, so callers can
     * express an update as "the same book but with a corrected title".
     */
    public Builder toBuilder() {
        return new Builder()
                .isbn(isbn)
                .title(title)
                .author(author)
                .publicationYear(publicationYear)
                .genres(genres);
    }

    public String getIsbn() {
        return isbn;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public int getPublicationYear() {
        return publicationYear;
    }

    /** @return an unmodifiable view of the genres this title belongs to. */
    public Set<String> getGenres() {
        return genres;
    }

    /**
     * Normalises an ISBN for storage and lookup by discarding the hyphens and
     * spaces humans sprinkle through them, so {@code 978-0-13-235088-4} and
     * {@code 9780132350884} resolve to the same catalogue record.
     */
    public static String normaliseIsbn(String rawIsbn) {
        String normalised = Validate.notBlank(rawIsbn, "isbn")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
        if (!normalised.matches("\\d{9}[\\dX]|\\d{13}")) {
            throw new ValidationException(
                    "isbn must be a 10- or 13-character ISBN but was '" + rawIsbn + "'");
        }
        return normalised;
    }

    /** Identity is the ISBN: two records describing the same title are the same book. */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Book book && isbn.equals(book.isbn);
    }

    @Override
    public int hashCode() {
        return Objects.hash(isbn);
    }

    @Override
    public String toString() {
        return "%s by %s (%d) [ISBN %s]".formatted(title, author, publicationYear, isbn);
    }

    /**
     * Builder pattern — a {@code Book} has enough fields that a positional
     * constructor becomes unreadable at the call site, and the builder gives a
     * single place to enforce the invariants before an instance ever exists.
     */
    public static final class Builder {

        private String isbn;
        private String title;
        private String author;
        private int publicationYear;
        private final Set<String> genres = new LinkedHashSet<>();

        /**
         * The clock "is this year in the future?" is judged against. Time is an
         * input everywhere else in the system, and it has to be one here too:
         * validating against the ambient system year would make a catalogue
         * record's acceptability depend on the wall clock rather than on the
         * library's own notion of today.
         */
        private Clock clock = Clock.systemDefaultZone();

        /** Supplies the clock the publication year is judged against. */
        public Builder clock(Clock clock) {
            this.clock = Validate.notNull(clock, "clock");
            return this;
        }

        public Builder isbn(String isbn) {
            this.isbn = normaliseIsbn(isbn);
            return this;
        }

        public Builder title(String title) {
            this.title = Validate.notBlank(title, "title");
            return this;
        }

        public Builder author(String author) {
            this.author = Validate.notBlank(author, "author");
            return this;
        }

        /**
         * Records the publication year. The range check is deferred to
         * {@link #build()} so that {@link Book#toBuilder()} — which replays this
         * setter before the caller has had a chance to supply a clock — cannot
         * reject a record against the wrong year.
         */
        public Builder publicationYear(int publicationYear) {
            this.publicationYear = publicationYear;
            return this;
        }

        public Builder genre(String genre) {
            this.genres.add(Validate.notBlank(genre, "genre").toLowerCase());
            return this;
        }

        public Builder genres(Collection<String> genres) {
            Validate.notNull(genres, "genres").forEach(this::genre);
            return this;
        }

        public Book build() {
            Validate.notBlank(isbn, "isbn");
            Validate.notBlank(title, "title");
            Validate.notBlank(author, "author");
            Validate.state(publicationYear != 0, "publicationYear is required");
            Validate.inRange(publicationYear, EARLIEST_PUBLICATION_YEAR,
                    Year.now(clock).getValue() + 1, "publicationYear");
            return new Book(this);
        }
    }
}
