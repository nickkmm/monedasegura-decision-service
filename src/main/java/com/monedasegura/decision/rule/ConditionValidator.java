package com.monedasegura.decision.rule;

import com.monedasegura.decision.feature.FeatureCatalog;
import com.monedasegura.decision.feature.FeatureDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Checks a raw condition, as deserialized from JSON, against the {@code ConditionSet} contract and the
 * {@link FeatureCatalog}. It reports every error it finds, with paths rooted at {@code condition}; an
 * empty list means the condition is valid.
 */
@Component
public class ConditionValidator {

	private static final String ROOT = "condition.all";

	public List<ConditionError> validate(Object condition) {
		List<ConditionError> errors = new ArrayList<>();
		if (!(condition instanceof Map<?, ?> map) || !(map.get("all") instanceof List<?> items)) {
			errors.add(new ConditionError(ROOT, "must be an array of conditions"));
			return errors;
		}
		if (items.isEmpty()) {
			errors.add(new ConditionError(ROOT, "must contain at least one condition"));
			return errors;
		}
		for (int i = 0; i < items.size(); i++) {
			validateItem(ROOT + "[" + i + "]", items.get(i), errors);
		}
		return errors;
	}

	private static void validateItem(String path, Object item, List<ConditionError> errors) {
		if (!(item instanceof Map<?, ?> map)) {
			errors.add(new ConditionError(path, "must be an object with feature, op and value"));
			return;
		}
		Optional<FeatureDefinition> feature = feature(map.get("feature"));
		if (feature.isEmpty()) {
			errors.add(new ConditionError(path + ".feature", "must be one of " + featureNames()));
		}
		String op = map.get("op") instanceof String text && Operators.ALL.contains(text) ? text : null;
		if (op == null) {
			errors.add(new ConditionError(path + ".op", "must be one of " + Operators.ALL));
		}
		else if (feature.isPresent() && !Operators.allowed(feature.get().type(), op)) {
			errors.add(new ConditionError(path + ".op", "must be one of " + Operators.allowedFor(feature.get().type())
					+ " for feature " + feature.get().name()));
		}
		if (feature.isPresent() && op != null) {
			validateValue(path + ".value", feature.get(), op, map.get("value"), errors);
		}
	}

	private static void validateValue(String path, FeatureDefinition feature, String op, Object value,
			List<ConditionError> errors) {
		if (value == null) {
			errors.add(new ConditionError(path, "is required"));
			return;
		}
		if (!Operators.IN.equals(op)) {
			scalarProblem(feature, value).ifPresent(problem -> errors.add(new ConditionError(path, problem)));
			return;
		}
		if (!(value instanceof List<?> list) || list.isEmpty()) {
			errors.add(new ConditionError(path, "must be a non-empty array for op in"));
			return;
		}
		list.stream()
			.map(element -> scalarProblem(feature, element))
			.flatMap(Optional::stream)
			.findFirst()
			.ifPresent(problem -> errors.add(new ConditionError(path, "every element " + problem)));
	}

	private static Optional<String> scalarProblem(FeatureDefinition feature, Object value) {
		return switch (feature.type()) {
			case NUMBER, INTEGER -> value instanceof Number ? Optional.empty()
					: Optional.of("must be a number for feature " + feature.name());
			case BOOLEAN -> value instanceof Boolean ? Optional.empty()
					: Optional.of("must be a boolean for feature " + feature.name());
			case STRING -> {
				if (!(value instanceof String text)) {
					yield Optional.of("must be a string for feature " + feature.name());
				}
				if (feature.allowedValues() != null && !feature.allowedValues().contains(text)) {
					yield Optional.of("must be one of " + feature.allowedValues() + " for feature " + feature.name());
				}
				yield Optional.empty();
			}
		};
	}

	private static Optional<FeatureDefinition> feature(Object name) {
		return FeatureCatalog.all().stream().filter(definition -> definition.name().equals(name)).findFirst();
	}

	private static List<String> featureNames() {
		return FeatureCatalog.all().stream().map(FeatureDefinition::name).toList();
	}

}
