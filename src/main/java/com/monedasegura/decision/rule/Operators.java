package com.monedasegura.decision.rule;

import com.monedasegura.decision.feature.FeatureType;
import java.util.List;
import java.util.Set;

/**
 * The comparison operators of a condition and the ones each feature type allows.
 */
final class Operators {

	static final String GT = ">";
	static final String GTE = ">=";
	static final String LT = "<";
	static final String LTE = "<=";
	static final String EQ = "=";
	static final String NE = "!=";
	static final String IN = "in";

	static final List<String> ALL = List.of(GT, GTE, LT, LTE, EQ, NE, IN);

	private static final Set<String> BOOLEAN = Set.of(EQ, NE);

	private static final Set<String> STRING = Set.of(EQ, NE, IN);

	private Operators() {
	}

	static boolean allowed(FeatureType type, String op) {
		return switch (type) {
			case NUMBER, INTEGER -> ALL.contains(op);
			case BOOLEAN -> BOOLEAN.contains(op);
			case STRING -> STRING.contains(op);
		};
	}

	static List<String> allowedFor(FeatureType type) {
		return ALL.stream().filter(op -> allowed(type, op)).toList();
	}

}
