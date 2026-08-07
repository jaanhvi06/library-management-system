package com.library.search;

import com.library.domain.Book;
import com.library.support.Validate;

import java.util.List;

/**
 * Composite strategy: matches when <em>any</em> delegate matches.
 *
 * <p>This is what backs a single "search the catalogue" box, where the patron
 * types "orwell" without telling the system whether that is a title or an
 * author. Note that it implements the very interface it aggregates, so it can be
 * registered and used exactly like a leaf strategy.</p>
 */
public class AnyFieldSearchStrategy implements SearchStrategy {

    public static final String NAME = "any";

    private final List<SearchStrategy> delegates;

    public AnyFieldSearchStrategy(List<SearchStrategy> delegates) {
        this.delegates = List.copyOf(Validate.notEmpty(delegates, "delegates"));
    }

    /** Convenience factory wiring up the standard title/author/ISBN/genre set. */
    public static AnyFieldSearchStrategy standard() {
        return new AnyFieldSearchStrategy(List.of(
                new TitleSearchStrategy(),
                new AuthorSearchStrategy(),
                new IsbnSearchStrategy(),
                new GenreSearchStrategy()));
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean matches(Book book, String query) {
        return delegates.stream().anyMatch(delegate -> delegate.matches(book, query));
    }
}
