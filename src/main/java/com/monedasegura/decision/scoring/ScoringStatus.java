package com.monedasegura.decision.scoring;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The state of the scoring-service circuit breaker and when it last changed.
 */
public class ScoringStatus {

	private final CircuitBreaker circuitBreaker;

	private final AtomicReference<Instant> lastStateChangeAt = new AtomicReference<>(Instant.now());

	ScoringStatus(CircuitBreaker circuitBreaker) {
		this.circuitBreaker = circuitBreaker;
		circuitBreaker.getEventPublisher()
			.onStateTransition(event -> lastStateChangeAt.set(event.getCreationTime().toInstant()));
	}

	public CircuitBreaker.State state() {
		return circuitBreaker.getState();
	}

	public Instant lastStateChangeAt() {
		return lastStateChangeAt.get();
	}

}
