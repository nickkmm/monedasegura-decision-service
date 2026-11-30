package com.monedasegura.decision.dashboard;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.monedasegura.decision.model.ModelVersionResponse;
import java.time.Instant;
import java.util.List;

/**
 * The contract's {@code DashboardMetrics}. {@code activeModel} is always present (null when no version is ACTIVE).
 */
public record DashboardMetrics(Instant from, Instant to, long decisions, Verdicts verdicts, Latency latencyMs,
		double degradedRate, long openCases, ModelVersionResponse activeModel, List<Alert> alerts) {

	public record Verdicts(@JsonProperty("APPROVE") long approve, @JsonProperty("REVIEW") long review,
			@JsonProperty("BLOCK") long block) {

	}

	public record Latency(long p50, long p95, long p99) {

	}

	public record Alert(AlertType type, String message, Instant at) {

	}

	public enum AlertType {

		QUALITY_GATE_FAILED, SCORING_UNAVAILABLE, REDIS_UNAVAILABLE

	}

}
