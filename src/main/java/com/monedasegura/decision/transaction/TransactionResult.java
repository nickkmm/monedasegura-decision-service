package com.monedasegura.decision.transaction;

import com.monedasegura.decision.decision.DecisionResponse;

/** The contract's {@code TransactionResult}: {@code decision} is null for {@code BALANCE_QUERY}. */
public record TransactionResult(TransactionResponse transaction, DecisionResponse decision) {

	public TransactionResult withoutScenario() {
		return new TransactionResult(transaction.withoutScenario(), decision);
	}

}
