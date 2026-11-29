package com.monedasegura.decision.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.monedasegura.decision.rbac.UserRef;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The contract's {@code ModelVersion}. {@code trainedBy} is always present (null for scheduled training);
 * {@code qualityGate} is left out when none was stored.
 */
public record ModelVersionResponse(UUID id, String version, String algorithm, ModelTrigger trigger, UserRef trainedBy,
		ModelStatus status, Metrics metrics, @JsonInclude(JsonInclude.Include.NON_NULL) QualityGate qualityGate,
		Instant trainedAt) {

	/** The scoring metrics kept in {@code metrics_json}; {@code rocAuc}, {@code rows} and {@code positives} are optional. */
	public record Metrics(double prAuc, @JsonInclude(JsonInclude.Include.NON_NULL) Double rocAuc, double precision,
			double recall, @JsonInclude(JsonInclude.Include.NON_NULL) Integer rows,
			@JsonInclude(JsonInclude.Include.NON_NULL) Integer positives, Map<String, Double> featureImportance) {

	}

	public record QualityGate(boolean passed, List<Check> checks) {

	}

	public record Check(String name, boolean passed, @JsonInclude(JsonInclude.Include.NON_NULL) String detail) {

	}

}
