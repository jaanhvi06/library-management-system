package com.library.service;

import com.library.domain.Book;
import com.library.exception.InvalidOperationException;
import com.library.repository.BookRepository;
import com.library.search.AnyFieldSearchStrategy;
import com.library.search.AuthorSearchStrategy;
import com.library.search.GenreSearchStrategy;
import com.library.search.IsbnSearchStrategy;
import com.library.search.SearchStrategy;
import com.library.search.TitleSearchStrategy;
import com.library.support.Validate;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Catalogue search, delegating the "does this match?" decision to a
 * {@link SearchStrategy}.
 *
 * <p>The service holds a registry of strategies keyed by name, so a caller can
 * ask for {@code search("author", "le guin")} or hand in a strategy object
 * directly. New search dimensions are added with {@link #register}, without this
 * class changing at all.</p>
 */
public class SearchService {

    private static final Logger LOGGER = Logger.getLogger(SearchService.class.getName());

    private final BookRepository bookRepository;
    private final Map<String, SearchStrategy> strategies = new LinkedHashMap<>();

    public SearchService(BookRepository bookRepository) {
        this.bookRepository = Validate.notNull(bookRepository, "bookRepository");

        // The out-of-the-box set. Anything else is added via register().
        // These go through the private helper rather than the public method:
        // calling an overridable method from a constructor would expose a
        // half-built object to any subclass that overrode it.
        put(new TitleSearchStrategy());
        put(new AuthorSearchStrategy());
        put(new IsbnSearchStrategy());
        put(new GenreSearchStrategy());
        put(AnyFieldSearchStrategy.standard());
    }

    /** Adds or replaces a strategy. This is the extension point. */
    public SearchService register(SearchStrategy strategy) {
        put(strategy);
        return this;
    }

    private void put(SearchStrategy strategy) {
        Validate.notNull(strategy, "strategy");
        strategies.put(strategy.name(), strategy);
    }

    /** @return the names of every registered strategy. */
    public Set<String> availableStrategies() {
        return Set.copyOf(strategies.keySet());
    }

    /** Runs a registered strategy by name. */
    public List<Book> search(String strategyName, String query) {
        SearchStrategy strategy = strategies.get(Validate.notBlank(strategyName, "strategyName"));
        if (strategy == null) {
            throw new InvalidOperationException(
                    "Unknown search strategy '%s'. Available: %s".formatted(strategyName, strategies.keySet()));
        }
        return search(strategy, query);
    }

    /** Runs a strategy supplied directly, registered or not. */
    public List<Book> search(SearchStrategy strategy, String query) {
        Validate.notNull(strategy, "strategy");
        if (query == null || query.isBlank()) {
            return List.of();
        }

        List<Book> results = bookRepository.findMatching(strategy.asPredicate(query)).stream()
                .sorted(Comparator.comparing(Book::getTitle))
                .toList();

        LOGGER.fine(() -> "Search [%s] '%s' matched %d title(s)"
                .formatted(strategy.name(), query, results.size()));
        return results;
    }

    public List<Book> byTitle(String query) {
        return search(TitleSearchStrategy.NAME, query);
    }

    public List<Book> byAuthor(String query) {
        return search(AuthorSearchStrategy.NAME, query);
    }

    public List<Book> byIsbn(String query) {
        return search(IsbnSearchStrategy.NAME, query);
    }

    public List<Book> byGenre(String query) {
        return search(GenreSearchStrategy.NAME, query);
    }

    /** Single-box search across title, author, ISBN and genre at once. */
    public List<Book> byAnyField(String query) {
        return search(AnyFieldSearchStrategy.NAME, query);
    }
}
