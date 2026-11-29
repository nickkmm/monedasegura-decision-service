package com.monedasegura.decision.scoring;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The last {@code GET /health} of the scoring-service. Before the first check every value is null; a failed check
 * is {@link #UNREACHABLE} with no active model.
 */
public class ScoringHealth {

	/** Internal only: the contract's statuses are {@code UP} and {@code DEGRADED}. */
	public static final String UNREACHABLE = "UNREACHABLE";

	private final AtomicReference<Snapshot> snapshot = new AtomicReference<>(new Snapshot(null, null, null));

	public void record(String status, String activeModel, Instant checkedAt) {
		snapshot.set(new Snapshot(status, activeModel, checkedAt));
	}

	public Snapshot snapshot() {
		return snapshot.get();
	}

	public record Snapshot(String status, String activeModel, Instant checkedAt) {

	}

}
