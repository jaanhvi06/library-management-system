package com.library.recommendation;

import java.util.Map;

/**
 * The result of scoring the catalogue for one patron.
 *
 * @param combined       ISBN to final score
 * @param topContributor ISBN to the rationale of whichever strategy contributed
 *                       most of that score — this becomes the recommendation's
 *                       user-facing explanation
 */
public record ScoreBreakdown(Map<String, Double> combined, Map<String, String> topContributor) {

    public ScoreBreakdown {
        combined = Map.copyOf(combined);
        topContributor = Map.copyOf(topContributor);
    }
}
