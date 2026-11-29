package com.monedasegura.decision.scoring;

/**
 * The result of {@code PUT /active-model}. On failure the scoring-service keeps serving its previous model.
 */
public sealed interface ActivationOutcome {

	record Loaded(String version) implements ActivationOutcome {

	}

	record Failed(Reason reason, String detail) implements ActivationOutcome {

	}

	enum Reason {

		NOT_FOUND, SHA_MISMATCH, ERROR, TIMEOUT

	}

}
