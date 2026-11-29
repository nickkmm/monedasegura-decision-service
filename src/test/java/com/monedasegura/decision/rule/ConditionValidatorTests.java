package com.monedasegura.decision.rule;

import static com.monedasegura.decision.rule.RuleFixtures.condition;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConditionValidatorTests {

	private final ConditionValidator validator = new ConditionValidator();

	@Test
	void seedConditionsAreValid() {
		RuleFixtures.SEED_CONDITIONS
			.forEach((code, condition) -> assertThat(validator.validate(condition)).as(code).isEmpty());
	}

	@Test
	void validConditionsOnEveryType() {
		assertThat(validator.validate(all(condition("category", "in", List.of("travel", "unknown")),
				condition("category", "!=", "home"), condition("is_night", "!=", false),
				condition("hour_of_day", "in", List.of(22, 23)), condition("tx_count_1h", ">", 5.5))))
			.isEmpty();
	}

	@Test
	void rejectsAnUnknownFeature() {
		assertThat(fields(all(condition("velocity", ">", 5)))).containsExactly("condition.all[0].feature");
	}

	@Test
	void rejectsAnOrderingOperatorOnABoolean() {
		assertThat(fields(all(condition("is_new_device", ">", true)))).containsExactly("condition.all[0].op");
	}

	@Test
	void rejectsAnUnknownOperator() {
		assertThat(fields(all(condition("amount", "~", 5)))).containsExactly("condition.all[0].op");
	}

	@Test
	void rejectsAStringValueForANumber() {
		assertThat(fields(all(condition("amount", ">=", "5")))).containsExactly("condition.all[0].value");
	}

	@Test
	void rejectsAnUnknownCategory() {
		assertThat(fields(all(condition("category", "=", "casino")))).containsExactly("condition.all[0].value");
		assertThat(fields(all(condition("category", "in", List.of("travel", "casino")))))
			.containsExactly("condition.all[0].value");
	}

	@Test
	void rejectsABadInValue() {
		assertThat(fields(all(condition("category", "in", List.of())))).containsExactly("condition.all[0].value");
		assertThat(fields(all(condition("category", "in", "travel")))).containsExactly("condition.all[0].value");
		assertThat(fields(all(condition("hour_of_day", "in", List.of(1, "2")))))
			.containsExactly("condition.all[0].value");
	}

	@Test
	void rejectsAMissingValueAndANonBooleanValue() {
		Map<String, Object> missing = new HashMap<>(Map.of("feature", "amount", "op", ">"));
		assertThat(fields(all(missing, condition("is_night", "=", "true"))))
			.containsExactly("condition.all[0].value", "condition.all[1].value");
	}

	@Test
	void rejectsAnEmptyOrMissingAll() {
		assertThat(fields(Map.of("all", List.of()))).containsExactly("condition.all");
		assertThat(fields(Map.of())).containsExactly("condition.all");
		assertThat(fields(Map.of("all", "x"))).containsExactly("condition.all");
		assertThat(fields(null)).containsExactly("condition.all");
	}

	@Test
	void rejectsAnItemThatIsNotAnObject() {
		assertThat(fields(Map.of("all", List.of("score >= 0.9")))).containsExactly("condition.all[0]");
	}

	@Test
	void reportsEveryError() {
		List<ConditionError> errors = validator.validate(all(condition("velocity", ">", 5),
				condition("is_new_device", ">", 1), condition("amount", ">=", 3000000)));

		assertThat(errors).extracting(ConditionError::field)
			.containsExactly("condition.all[0].feature", "condition.all[1].op", "condition.all[1].value");
		assertThat(errors).allSatisfy(error -> assertThat(error.message()).isNotBlank());
	}

	@SafeVarargs
	private static Map<String, Object> all(Map<String, Object>... conditions) {
		return Map.of("all", List.of(conditions));
	}

	private List<String> fields(Object condition) {
		return validator.validate(condition).stream().map(ConditionError::field).toList();
	}

}
