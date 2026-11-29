package com.monedasegura.decision.customer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SessionEventController {

	private final SessionEventService service;

	public SessionEventController(SessionEventService service) {
		this.service = service;
	}

	@PostMapping("/session-events")
	@PreAuthorize("hasAuthority('SIMULATOR_RUN')")
	public ResponseEntity<SessionEventResponse> submit(
			@RequestHeader("Idempotency-Key") @Size(min = 8, max = 64) String idempotencyKey,
			@Valid @RequestBody SessionEventInput input) {
		SessionEventSubmission submission = service.submit(input, idempotencyKey);
		return ResponseEntity.status(submission.replay() ? HttpStatus.OK : HttpStatus.CREATED)
			.body(submission.event());
	}

}
