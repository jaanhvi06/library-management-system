package com.library.recommendation;

import com.library.domain.Book;
import com.library.domain.Patron;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ranks titles by how often the library as a whole borrows them.
 *
 * <p>Unglamorous, but it is the safety net: it is the only strategy that still
 * produces suggestions for a patron with no history and no stated preferences,
 * so the composite always has something to fall back on.</p>
 *
 * <p>Cost: O(C), since the borrow counts were tallied when the context was built.</p>
 */
public class PopularityRecommendationStrategy implements RecommendationStrategy {

    @Override
    public String name() {
        return "popularity";
    }

    @Override
    public String rationale() {
        return "popular with other readers";
    }

    @Override
    public Map<String, Double> scoreCandidates(Patron patron, RecommendationContext context) {
        int busiest = context.maxBorrowCount();
        if (busiest == 0) {
            return Map.of();
        }

        Map<String, Double> scores = new LinkedHashMap<>();
        for (Book candidate : context.candidates()) {
            int borrows = context.borrowCount(candidate.getIsbn());
            if (borrows > 0) {
                scores.put(candidate.getIsbn(), (double) borrows / busiest);
            }
        }
        return scores;
    }
}
