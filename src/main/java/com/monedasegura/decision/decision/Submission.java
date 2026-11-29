package com.monedasegura.decision.decision;

import com.monedasegura.decision.transaction.TransactionResult;

/** The result of {@link DecisionPipeline#submit}; {@code replay} when the idempotency key was already stored. */
public record Submission(TransactionResult result, boolean replay) {

}
