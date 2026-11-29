package com.monedasegura.decision.decision;

import java.time.Instant;
import java.util.UUID;

/**
 * The value of a record on the {@code decisions} topic, keyed by the transaction id. {@code score} is null when the
 * decision is degraded; {@code modelVersion} is the version string (for example {@code v1}) or null.
 */
public record DecisionEvent(UUID decisionId, UUID transactionId, DecisionKind kind, Verdict verdict, Double score,
		boolean degraded, String modelVersion, Instant decidedAt) {

}
