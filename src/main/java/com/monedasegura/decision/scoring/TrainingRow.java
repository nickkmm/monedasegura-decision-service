package com.monedasegura.decision.scoring;

import com.monedasegura.decision.feature.FeatureVector;

/**
 * {@code TrainingRow} of scoring-api.yaml: {@code label} is 1 for fraud and 0 for legitimate.
 */
public record TrainingRow(FeatureVector features, int label) {

}
