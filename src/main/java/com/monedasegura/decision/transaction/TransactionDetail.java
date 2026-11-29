package com.monedasegura.decision.transaction;

import com.monedasegura.decision.customer.CustomerResponse;
import com.monedasegura.decision.decision.DecisionResponse;
import java.util.List;

/** The contract's {@code TransactionDetail}: the original decision first, then the re-evaluations. */
public record TransactionDetail(TransactionResponse transaction, CustomerResponse customer,
		List<DecisionResponse> decisions) {

	public TransactionDetail withoutScenario() {
		return new TransactionDetail(transaction.withoutScenario(), customer, decisions);
	}

}
