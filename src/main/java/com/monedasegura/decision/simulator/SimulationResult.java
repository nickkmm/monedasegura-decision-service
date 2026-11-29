package com.monedasegura.decision.simulator;

import com.monedasegura.decision.customer.CustomerResponse;
import com.monedasegura.decision.customer.SessionEventResponse;
import com.monedasegura.decision.transaction.TransactionResult;
import java.util.List;

/** The contract's {@code SimulationResult}: what a run generated, in submission order, and how it was decided. */
public record SimulationResult(SimulationScenario scenario, CustomerResponse customer,
		List<SessionEventResponse> sessionEvents, List<TransactionResult> results) {

	public SimulationResult withoutScenario() {
		return new SimulationResult(scenario, customer, sessionEvents,
				results.stream().map(TransactionResult::withoutScenario).toList());
	}

}
