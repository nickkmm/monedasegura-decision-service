package com.monedasegura.decision.scoring;

import java.util.UUID;

/**
 * {@code ScoreResponse} of scoring-api.yaml.
 */
record ScoreResponse(UUID transactionId, double score, String modelVersion, long latencyMs) {

}
