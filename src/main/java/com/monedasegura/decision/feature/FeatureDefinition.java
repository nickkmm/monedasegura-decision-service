package com.monedasegura.decision.feature;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * A catalog entry, shaped like {@code FeatureDefinition} in decision-api.yaml. The default value is
 * used when computing the vector but is not part of the contract, so it is never serialized.
 */
public record FeatureDefinition(
		String name,
		FeatureType type,
		String description,
		@JsonInclude(JsonInclude.Include.NON_NULL) List<String> allowedValues,
		@JsonIgnore Object defaultValue) {

}
