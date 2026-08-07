package com.library.recommendation;

import com.library.domain.Patron;

import java.util.HashMap;
import java.util.Map;

/**
 * One way of deciding what a patron might enjoy next — Strategy again, this time
 * over recommendation algorithms.
 *
 * <p>Implementations are pure functions: given a patron and a
 * {@link RecommendationContext}, produce a score per candidate ISBN. They hold
 * no state and touch no repositories, which makes them individually testable
 * and freely composable (see {@link WeightedCompositeRecommendationStrategy}).</p>
 *
 * <p>By convention scores are normalised to the range {@code [0, 1]} so that the
 * composite can blend them meaningfully; a strategy with nothing to say returns
 * an empty map rather than a map of zeroes.</p>
 */
public interface RecommendationStrategy {

    /** Short identifier for logs and reports. */
    String name();

    /** Patron-facing explanation of why this strategy suggests a title. */
    String rationale();

    /** @return candidate ISBN to score in {@code [0, 1]}. */
    Map<String, Double> scoreCandidates(Patron patron, RecommendationContext context);

    /**
     * Scores candidates and attributes each score to a rationale.
     *
     * <p>Leaf strategies attribute everything to themselves; the composite
     * overrides this to name whichever delegate contributed most.</p>
     */
    default ScoreBreakdown scoreWithBreakdown(Patron patron, RecommendationContext context) {
        Map<String, Double> scores = scoreCandidates(patron, context);
        Map<String, String> attribution = new HashMap<>();
        scores.keySet().forEach(isbn -> attribution.put(isbn, rationale()));
        return new ScoreBreakdown(scores, attribution);
    }
}
