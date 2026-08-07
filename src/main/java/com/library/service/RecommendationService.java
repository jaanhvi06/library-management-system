package com.library.service;

import com.library.domain.Book;
import com.library.domain.Patron;
import com.library.recommendation.Recommendation;
import com.library.recommendation.RecommendationContext;
import com.library.recommendation.RecommendationStrategy;
import com.library.recommendation.ScoreBreakdown;
import com.library.repository.BookRepository;
import com.library.repository.LoanRepository;
import com.library.support.Validate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Suggests what a patron might like to read next.
 *
 * <p>The service itself contains no recommendation logic — that all lives in the
 * injected {@link RecommendationStrategy}, which is typically a weighted blend of
 * several algorithms. What this class does is the surrounding work: build the
 * indexed {@link RecommendationContext} once, run the strategy over it, drop
 * anything the patron cannot actually get hold of, and rank the survivors.</p>
 */
public class RecommendationService {

    private static final Logger LOGGER = Logger.getLogger(RecommendationService.class.getName());

    /** Suggestions below this score are noise and are not worth showing. */
    private static final double MINIMUM_SCORE = 0.01;

    private final BookRepository bookRepository;
    private final LoanRepository loanRepository;
    private final PatronService patronService;
    private final InventoryService inventoryService;
    private final RecommendationStrategy strategy;

    public RecommendationService(BookRepository bookRepository,
                                 LoanRepository loanRepository,
                                 PatronService patronService,
                                 InventoryService inventoryService,
                                 RecommendationStrategy strategy) {
        this.bookRepository = Validate.notNull(bookRepository, "bookRepository");
        this.loanRepository = Validate.notNull(loanRepository, "loanRepository");
        this.patronService = Validate.notNull(patronService, "patronService");
        this.inventoryService = Validate.notNull(inventoryService, "inventoryService");
        this.strategy = Validate.notNull(strategy, "strategy");
    }

    /** Top {@code limit} suggestions for a patron, best first. */
    public List<Recommendation> recommendFor(String patronId, int limit) {
        return recommendFor(patronId, limit, false);
    }

    /**
     * @param onlyIfObtainable when {@code true}, drops titles with no lendable
     *                         copy anywhere — recommending a book the patron
     *                         cannot borrow today is a poor experience, but it is
     *                         still useful for building a reading list
     */
    public List<Recommendation> recommendFor(String patronId, int limit, boolean onlyIfObtainable) {
        Patron patron = patronService.require(patronId);
        Validate.positive(limit, "limit");

        RecommendationContext context =
                RecommendationContext.build(patron.getId(), bookRepository, loanRepository);

        ScoreBreakdown breakdown = strategy.scoreWithBreakdown(patron, context);
        Map<String, Book> catalogue = context.booksByIsbn();

        List<Recommendation> ranked = new ArrayList<>();
        breakdown.combined().forEach((isbn, score) -> {
            Book book = catalogue.get(isbn);
            if (book == null || score < MINIMUM_SCORE) {
                return;
            }
            if (onlyIfObtainable && inventoryService.availableCount(isbn) == 0) {
                return;
            }
            ranked.add(new Recommendation(book, score,
                    breakdown.topContributor().getOrDefault(isbn, strategy.rationale())));
        });

        Collections.sort(ranked);
        List<Recommendation> top = ranked.size() <= limit ? List.copyOf(ranked)
                : List.copyOf(ranked.subList(0, limit));

        LOGGER.fine(() -> "Generated %d recommendation(s) for %s using strategy '%s'"
                .formatted(top.size(), patron.getName(), strategy.name()));
        return top;
    }

    /** @return the strategy in use, for display in reports. */
    public RecommendationStrategy getStrategy() {
        return strategy;
    }
}
