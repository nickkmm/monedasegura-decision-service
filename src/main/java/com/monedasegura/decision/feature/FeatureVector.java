package com.monedasegura.decision.feature;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The feature vector v1: exactly the 19 catalog names in catalog order. It serializes to the flat
 * {@code Features} object of scoring-api.yaml, which is also the content of {@code decision.features_json}.
 */
public final class FeatureVector {

	private final Map<String, Object> values;

	private FeatureVector(Map<String, Object> values) {
		this.values = values;
	}

	public static FeatureVector of(Map<String, Object> values) {
		if (!values.keySet().equals(Set.copyOf(FeatureCatalog.vectorNames()))) {
			throw new IllegalArgumentException("A feature vector needs exactly the catalog features "
					+ FeatureCatalog.vectorNames() + ", got " + values.keySet());
		}
		Map<String, Object> ordered = new LinkedHashMap<>();
		for (String name : FeatureCatalog.vectorNames()) {
			ordered.put(name, values.get(name));
		}
		return new FeatureVector(Collections.unmodifiableMap(ordered));
	}

	public Object get(String name) {
		return values.get(name);
	}

	@JsonValue
	public Map<String, Object> asMap() {
		return values;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof FeatureVector vector && values.equals(vector.values);
	}

	@Override
	public int hashCode() {
		return values.hashCode();
	}

	@Override
	public String toString() {
		return values.toString();
	}

}
