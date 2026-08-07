package com.library.recommendation;

import com.library.domain.Book;
import com.library.domain.Loan;
import com.library.domain.Patron;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * "You have read three Le Guin novels, here is a fourth."
 *
 * <p>Counts how often each author appears in the patron's borrowing history and
 * scores unread titles by that author in proportion to the strongest affinity.</p>
 *
 * <p>Cost: O(H) to tally the history, then O(C) over the candidates.</p>
 */
public class AuthorAffinityRecommendationStrategy implements RecommendationStrategy {

    @Override
    public String name() {
        return "author-affinity";
    }

    @Override
    public String rationale() {
        return "by an author you have borrowed before";
    }

    @Override
    public Map<String, Double> scoreCandidates(Patron patron, RecommendationContext context) {
        if (context.historyIsEmpty()) {
            return Map.of();
        }

        // Tally borrows per author from the patron's own history.
        Map<String, Integer> borrowsByAuthor = new HashMap<>();
        for (Loan loan : context.patronHistory()) {
            Book borrowed = context.booksByIsbn().get(loan.getIsbn());
            if (borrowed != null) {
                borrowsByAuthor.merge(borrowed.getAuthor(), 1, Integer::sum);
            }
        }
        if (borrowsByAuthor.isEmpty()) {
            return Map.of();
        }

        int strongestAffinity = borrowsByAuthor.values().stream()
                .mapToInt(Integer::intValue).max().orElse(1);

        Map<String, Double> scores = new LinkedHashMap<>();
        for (Book candidate : context.candidates()) {
            int affinity = borrowsByAuthor.getOrDefault(candidate.getAuthor(), 0);
            if (affinity > 0) {
                scores.put(candidate.getIsbn(), (double) affinity / strongestAffinity);
            }
        }
        return scores;
    }
}
