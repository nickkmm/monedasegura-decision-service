package com.monedasegura.decision.scoring;

/**
 * The result of a score call: a score, or the reason there is none (then the decision uses rules only and is
 * {@code degraded}).
 */
public sealed interface ScoreOutcome {

	record Scored(double score, String modelVersion, long latencyMs) implements ScoreOutcome {

	}

	record Unavailable(Reason reason) implements ScoreOutcome {

	}

	enum Reason {

		TIMEOUT, CIRCUIT_OPEN, NO_MODEL, ERROR

	}

}
