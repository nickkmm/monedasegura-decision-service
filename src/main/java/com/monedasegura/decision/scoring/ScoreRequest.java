package com.monedasegura.decision.scoring;

import com.monedasegura.decision.feature.FeatureVector;
import java.util.UUID;

/**
 * {@code ScoreRequest} of scoring-api.yaml: the vector holds exactly the 19 catalog features.
 */
record ScoreRequest(UUID transactionId, FeatureVector features) {

}
