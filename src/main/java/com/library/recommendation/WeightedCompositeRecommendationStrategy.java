package com.library.recommendation;

import com.library.domain.Patron;
import com.library.support.Validate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Blends several strategies into one, weighting each by how much the library
 * trusts it — Composite and Strategy working together.
 *
 * <p>It implements {@link RecommendationStrategy} itself, so callers treat a
 * blend of four algorithms exactly as they would treat a single one, and the
 * blend can even be nested inside another blend.</p>
 *
 * <p>Each delegate contributes {@code weight x score}; the total is divided by
 * the sum of the weights to keep the result in {@code [0, 1]}. Along the way the
 * composite remembers which delegate contributed most to each title, which is
 * what gives the final recommendation its human-readable reason.</p>
 */
public class WeightedCompositeRecommendationStrategy implements RecommendationStrategy {

    private final Map<RecommendationStrategy, Double> weightedStrategies;
    private final double totalWeight;

    private WeightedCompositeRecommendationStrategy(Map<RecommendationStrategy, Double> weightedStrategies) {
        Validate.state(!weightedStrategies.isEmpty(), "a composite needs at least one strategy");
        this.weightedStrategies = new LinkedHashMap<>(weightedStrategies);
        this.totalWeight = weightedStrategies.values().stream().mapToDouble(Double::doubleValue).sum();
        Validate.state(totalWeight > 0, "the combined strategy weights must be positive");
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * The blend the library uses by default: personal signals dominate, with
     * popularity kept deliberately low so it only breaks ties rather than
     * flooding every patron with the same bestsellers.
     */
    public static WeightedCompositeRecommendationStrategy standard() {
        return builder()
                .add(new AuthorAffinityRecommendationStrategy(), 3.0)
                .add(new GenreAffinityRecommendationStrategy(), 2.5)
                .add(new CollaborativeFilteringRecommendationStrategy(), 2.0)
                .add(new PopularityRecommendationStrategy(), 0.5)
                .build();
    }

    @Override
    public String name() {
        return "weighted-composite";
    }

    @Override
    public String rationale() {
        return "suggested for you";
    }

    @Override
    public Map<String, Double> scoreCandidates(Patron patron, RecommendationContext context) {
        return scoreWithBreakdown(patron, context).combined();
    }

    @Override
    public ScoreBreakdown scoreWithBreakdown(Patron patron, RecommendationContext context) {
        Map<String, Double> combined = new LinkedHashMap<>();
        Map<String, String> topRationale = new LinkedHashMap<>();
        Map<String, Double> topContribution = new LinkedHashMap<>();

        weightedStrategies.forEach((strategy, weight) ->
                strategy.scoreCandidates(patron, context).forEach((isbn, score) -> {
                    double contribution = weight * score;
                    combined.merge(isbn, contribution, Double::sum);

                    // Remember the loudest voice, so we can explain the suggestion.
                    if (contribution > topContribution.getOrDefault(isbn, 0.0)) {
                        topContribution.put(isbn, contribution);
                        topRationale.put(isbn, strategy.rationale());
                    }
                }));

        Map<String, Double> normalised = new LinkedHashMap<>();
        combined.forEach((isbn, score) -> normalised.put(isbn, score / totalWeight));
        return new ScoreBreakdown(normalised, topRationale);
    }

    /** Fluent assembly, so the weighting reads as a table at the call site. */
    public static final class Builder {

        private final Map<RecommendationStrategy, Double> weightedStrategies = new LinkedHashMap<>();

        public Builder add(RecommendationStrategy strategy, double weight) {
            Validate.notNull(strategy, "strategy");
            Validate.state(weight > 0, "weight for " + strategy.name() + " must be positive");
            weightedStrategies.put(strategy, weight);
            return this;
        }

        public WeightedCompositeRecommendationStrategy build() {
            return new WeightedCompositeRecommendationStrategy(weightedStrategies);
        }
    }
}
