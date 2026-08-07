package com.library.recommendation;

import com.library.domain.Book;
import com.library.domain.Loan;
import com.library.domain.Patron;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Scores titles by how well their genres line up with the patron's tastes.
 *
 * <p>Taste is drawn from two places: genres the patron has actually borrowed
 * (weight 1 per borrow) and genres they explicitly declared when joining
 * (weight {@value #STATED_PREFERENCE_WEIGHT}). Weighting stated preferences
 * higher is what lets a brand-new member with no loans still get sensible
 * suggestions — the cold-start problem the other history-based strategies
 * cannot address.</p>
 *
 * <p>Cost: O(H) over the history plus O(C x G) over candidates and their genres,
 * where G is tiny.</p>
 */
public class GenreAffinityRecommendationStrategy implements RecommendationStrategy {

    private static final double STATED_PREFERENCE_WEIGHT = 2.0;

    @Override
    public String name() {
        return "genre-affinity";
    }

    @Override
    public String rationale() {
        return "matches genres you enjoy";
    }

    @Override
    public Map<String, Double> scoreCandidates(Patron patron, RecommendationContext context) {
        Map<String, Double> genreWeights = new HashMap<>();

        // Declared preferences: available even with no borrowing history.
        for (String genre : patron.getPreferredGenres()) {
            genreWeights.merge(genre, STATED_PREFERENCE_WEIGHT, Double::sum);
        }

        // Revealed preferences: what they have actually taken home.
        for (Loan loan : context.patronHistory()) {
            Book borrowed = context.booksByIsbn().get(loan.getIsbn());
            if (borrowed != null) {
                borrowed.getGenres().forEach(genre -> genreWeights.merge(genre, 1.0, Double::sum));
            }
        }
        if (genreWeights.isEmpty()) {
            return Map.of();
        }

        Map<String, Double> raw = new LinkedHashMap<>();
        double highest = 0.0;
        for (Book candidate : context.candidates()) {
            double score = candidate.getGenres().stream()
                    .mapToDouble(genre -> genreWeights.getOrDefault(genre, 0.0))
                    .sum();
            if (score > 0) {
                raw.put(candidate.getIsbn(), score);
                highest = Math.max(highest, score);
            }
        }
        if (raw.isEmpty()) {
            return Map.of();
        }

        // Normalise to [0, 1] so this blends fairly with the other strategies.
        double divisor = highest;
        Map<String, Double> normalised = new LinkedHashMap<>();
        raw.forEach((isbn, score) -> normalised.put(isbn, score / divisor));
        return normalised;
    }
}
