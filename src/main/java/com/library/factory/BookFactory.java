package com.library.factory;

import com.library.domain.Book;
import com.library.exception.ValidationException;
import com.library.support.Validate;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;

/**
 * Factory for catalogue records.
 *
 * <p>It exists to concentrate the knowledge of <em>how a {@link Book} is built</em>
 * in one place — including the messy business of turning a delimited catalogue
 * import line into a validated object. Callers get a finished, valid {@code Book}
 * or a clear exception; they never assemble one field by field.</p>
 */
public class BookFactory {

    private final Clock clock;

    /** Uses the system clock — convenient for standalone parsing and for tests. */
    public BookFactory() {
        this(Clock.systemDefaultZone());
    }

    /**
     * @param clock the clock the "not published in the future" check is judged
     *              against, so the factory agrees with the rest of the system
     *              about what year it is
     */
    public BookFactory(Clock clock) {
        this.clock = Validate.notNull(clock, "clock");
    }

    /** Builds a book from individual fields. */
    public Book create(String isbn, String title, String author, int publicationYear, List<String> genres) {
        return Book.builder()
                .clock(clock)
                .isbn(isbn)
                .title(title)
                .author(author)
                .publicationYear(publicationYear)
                .genres(genres == null ? List.of() : genres)
                .build();
    }

    /**
     * Builds a book from a pipe-delimited catalogue import line:
     * {@code isbn|title|author|year|genre,genre,...}
     *
     * <p>This is the kind of parsing that tends to get copy-pasted into three
     * different callers; keeping it behind the factory means the format is
     * defined exactly once.</p>
     */
    public Book createFromCatalogueLine(String line) {
        if (line == null || line.isBlank()) {
            throw new ValidationException("catalogue line must not be blank");
        }

        String[] fields = line.split("\\|");
        if (fields.length < 4) {
            throw new ValidationException(
                    "catalogue line needs at least isbn|title|author|year but was: " + line);
        }

        int year;
        try {
            year = Integer.parseInt(fields[3].strip());
        } catch (NumberFormatException notANumber) {
            throw new ValidationException(
                    "publication year '" + fields[3].strip() + "' is not a number", notANumber);
        }

        List<String> genres = fields.length > 4 && !fields[4].isBlank()
                ? Arrays.stream(fields[4].split(",")).map(String::strip).filter(g -> !g.isEmpty()).toList()
                : List.of();

        return create(fields[0].strip(), fields[1].strip(), fields[2].strip(), year, genres);
    }
}
