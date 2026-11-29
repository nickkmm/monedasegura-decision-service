package com.monedasegura.decision.scoring;

import java.time.Instant;

/**
 * {@code TrainedModel} of scoring-api.yaml: a stored candidate, not yet active.
 */
public record TrainedModel(String version, String algorithm, String artifactUri, String sha256,
		String featureSchemaVersion, Metrics metrics, Instant trainedAt) {

}
