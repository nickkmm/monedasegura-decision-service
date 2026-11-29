package com.monedasegura.decision.scoring;

/**
 * The result of {@code GET /health}: what the scoring-service reported, or why it could not be asked.
 */
public sealed interface HealthOutcome {

	/** {@code status} is {@code UP} or {@code DEGRADED}; {@code activeModel} is null when no model is loaded. */
	record Reported(String status, String activeModel) implements HealthOutcome {

	}

	record Unreachable(String detail) implements HealthOutcome {

	}

}
