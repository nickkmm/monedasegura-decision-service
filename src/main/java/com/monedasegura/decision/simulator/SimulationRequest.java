package com.monedasegura.decision.simulator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** The contract's {@code SimulationRequest}. {@code customerId} is required except for ORIGINATION. */
public record SimulationRequest(@NotNull SimulationScenario scenario, UUID customerId,
		@Min(1) @Max(50) Integer count) {

	public static final int DEFAULT_COUNT = 1;

	public SimulationRequest {
		count = (count != null) ? count : DEFAULT_COUNT;
	}

}
