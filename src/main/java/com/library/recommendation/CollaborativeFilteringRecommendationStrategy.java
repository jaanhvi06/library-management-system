package com.library.recommendation;

import com.library.domain.Patron;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * "Readers who borrowed what you borrowed also borrowed these."
 *
 * <p>Classic user-based collaborative filtering. Similarity between two patrons
 * is the <b>Jaccard index</b> of their borrowing sets — the size of the overlap
 * divided by the size of the union — which rewards genuinely shared taste while
 * discounting the patron who borrows everything and therefore overlaps with
 * everyone.</p>
 *
 * <p><b>Efficiency.</b> The naive approach compares the target against every
 * other member: O(P x B). Instead this walks the inverted index the context
 * already built (ISBN to the patrons who borrowed it) and only ever visits
 * patrons who share at least one title with the target. For a realistic
 * catalogue that is a small fraction of the membership, so the cost is
 * O(sum over the target's titles of the number of borrowers of each), which is
 * far below O(P) in practice.</p>
 */
public class CollaborativeFilteringRecommendationStrategy implements RecommendationStrategy {

    @Override
    public String name() {
        return "collaborative-filtering";
    }

    @Override
    public String rationale() {
        return "readers with similar taste borrowed it";
    }

    @Override
    public Map<String, Double> scoreCandidates(Patron patron, RecommendationContext context) {
        Set<String> mine = context.isbnsBorrowedBy(patron.getId());
        if (mine.isEmpty()) {
            return Map.of();
        }

        // Walk the inverted index to reach only patrons who overlap with us,
        // counting the size of each overlap as we go.
        Map<String, Integer> overlapByPatron = new HashMap<>();
        for (String isbn : mine) {
            for (String neighbour : context.patronsWhoBorrowed(isbn)) {
                if (!neighbour.equals(patron.getId())) {
                    overlapByPatron.merge(neighbour, 1, Integer::sum);
                }
            }
        }
        if (overlapByPatron.isEmpty()) {
            return Map.of();
        }

        // Turn raw overlap into Jaccard similarity, then let each neighbour vote
        // for the titles they read and we have not.
        Map<String, Double> raw = new HashMap<>();
        double highest = 0.0;
        for (Map.Entry<String, Integer> neighbour : overlapByPatron.entrySet()) {
            Set<String> theirs = context.isbnsBorrowedBy(neighbour.getKey());
            int intersection = neighbour.getValue();
            int union = mine.size() + theirs.size() - intersection;
            if (union == 0) {
                continue;
            }
            double similarity = (double) intersection / union;

            for (String isbn : theirs) {
                if (!mine.contains(isbn) && context.booksByIsbn().containsKey(isbn)) {
                    double updated = raw.merge(isbn, similarity, Double::sum);
                    highest = Math.max(highest, updated);
                }
            }
        }
        if (raw.isEmpty()) {
            return Map.of();
        }

        double divisor = highest;
        Map<String, Double> normalised = new LinkedHashMap<>();
        raw.forEach((isbn, score) -> normalised.put(isbn, score / divisor));
        return normalised;
    }
}
