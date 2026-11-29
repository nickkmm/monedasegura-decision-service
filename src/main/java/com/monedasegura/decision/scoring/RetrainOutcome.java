package com.monedasegura.decision.scoring;

/**
 * The result of {@code POST /retrain}.
 */
public sealed interface RetrainOutcome {

	record Trained(TrainedModel model) implements RetrainOutcome {

	}

	/** 409: that version already exists in the bucket. */
	record VersionExists(String detail) implements RetrainOutcome {

	}

	/** 422: not enough rows, or a single class only. */
	record Rejected(String detail) implements RetrainOutcome {

	}

	record Unavailable(Reason reason, String detail) implements RetrainOutcome {

	}

	enum Reason {

		TIMEOUT, ERROR

	}

}
