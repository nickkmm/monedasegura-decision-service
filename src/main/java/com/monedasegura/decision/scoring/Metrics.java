package com.monedasegura.decision.scoring;

import java.util.Map;

/**
 * {@code Metrics} of scoring-api.yaml: validation metrics of a trained model. {@code rocAuc} is optional.
 */
public record Metrics(double prAuc, Double rocAuc, double precision, double recall, int rows, int positives,
		Map<String, Double> featureImportance) {

}
