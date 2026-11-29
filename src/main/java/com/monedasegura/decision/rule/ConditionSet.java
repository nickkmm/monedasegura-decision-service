package com.monedasegura.decision.rule;

import java.util.List;
import java.util.Map;

/**
 * The conditions of a rule version, all of which must hold (AND), as stored in
 * {@code rule_version.condition_json}.
 */
public record ConditionSet(List<Condition> all) {

	public ConditionSet {
		all = List.copyOf(all);
	}

	/** Builds the set from a condition that {@link ConditionValidator} accepts. */
	public static ConditionSet from(Map<String, Object> json) {
		if (json == null || !(json.get("all") instanceof List<?> items) || items.isEmpty()) {
			throw new IllegalArgumentException("A condition needs a non-empty all array, got " + json);
		}
		return new ConditionSet(items.stream().map(ConditionSet::condition).toList());
	}

	private static Condition condition(Object item) {
		if (!(item instanceof Map<?, ?> map) || !(map.get("feature") instanceof String feature)
				|| !(map.get("op") instanceof String op) || map.get("value") == null) {
			throw new IllegalArgumentException("A condition needs a feature, an op and a value, got " + item);
		}
		Object value = map.get("value");
		return new Condition(feature, op, value instanceof List<?> list ? List.copyOf(list) : value);
	}

}
