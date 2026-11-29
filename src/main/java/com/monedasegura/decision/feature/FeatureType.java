package com.monedasegura.decision.feature;

import com.fasterxml.jackson.annotation.JsonValue;

public enum FeatureType {

	NUMBER("number"),
	INTEGER("integer"),
	BOOLEAN("boolean"),
	STRING("string");

	private final String value;

	FeatureType(String value) {
		this.value = value;
	}

	@JsonValue
	public String value() {
		return value;
	}

}
