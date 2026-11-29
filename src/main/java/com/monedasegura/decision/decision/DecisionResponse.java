package com.monedasegura.decision.decision;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The contract's {@code Decision}: {@code score}, {@code modelVersion} and {@code caseId} are null, not absent. */
public record DecisionResponse(UUID id, UUID transactionId, DecisionKind kind, Verdict verdict, Double score,
		String modelVersion, boolean degraded, Map<String, Object> features, List<RuleHitResponse> ruleHits,
		int latencyMs, Instant decidedAt, UUID caseId) {

}
