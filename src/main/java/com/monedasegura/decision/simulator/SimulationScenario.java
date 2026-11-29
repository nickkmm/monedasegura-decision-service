package com.monedasegura.decision.simulator;

import com.monedasegura.decision.transaction.Scenario;

/** The scenarios the simulator generates: every {@link Scenario} except {@code DATASET_FRAUD}. */
public enum SimulationScenario {

	NORMAL,
	CARD_FRAUD,
	ATO,
	ORIGINATION;

	public Scenario scenario() {
		return Scenario.valueOf(name());
	}

}
