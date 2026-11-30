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

	private final AtomicReference<Snapshot> snapshot = new AtomicReference<>(new Snapshot(null, null, null, null));

	/** Keeps the first {@code checkedAt} of a run of checks with no active model; a reported model clears it. */
	public void record(String status, String activeModel, Instant checkedAt) {
		snapshot.updateAndGet(previous -> {
			Instant noActiveModelSince = null;
			if (activeModel == null) {
				noActiveModelSince = previous.checkedAt() != null && previous.activeModel() == null
						? previous.noActiveModelSince() : checkedAt;
			}
			return new Snapshot(status, activeModel, checkedAt, noActiveModelSince);
		});
	}

	public Snapshot snapshot() {
		return snapshot.get();
	}

	/** {@code noActiveModelSince} is when the current run of checks with no active model began, or null. */
	public record Snapshot(String status, String activeModel, Instant checkedAt, Instant noActiveModelSince) {

	}

}
