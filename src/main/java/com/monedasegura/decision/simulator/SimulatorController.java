package com.monedasegura.decision.simulator;

import com.monedasegura.decision.transaction.ScenarioAccess;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SimulatorController {

	private final SimulatorService service;

	public SimulatorController(SimulatorService service) {
		this.service = service;
	}

	@PostMapping("/simulator/runs")
	@PreAuthorize("hasAuthority('SIMULATOR_RUN')")
	public ResponseEntity<SimulationResult> run(@Valid @RequestBody SimulationRequest request,
			Authentication authentication) {
		SimulationResult result = service.run(request);
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ScenarioAccess.canSee(authentication) ? result : result.withoutScenario());
	}

}
