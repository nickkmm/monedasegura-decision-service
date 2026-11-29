package com.monedasegura.decision.rule;

import static com.monedasegura.decision.rule.RuleFixtures.condition;
import static com.monedasegura.decision.rule.RuleFixtures.vector;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.feature.FeatureVector;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RuleEvaluatorTests {

	private final RuleEvaluator seedEvaluator = new RuleEvaluator(RuleFixtures::seedRules);

	@Test
	void highScoreBlocks() {
		Evaluation evaluation = seedEvaluator.evaluate(vector(Map.of()), 0.95);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.BLOCK);
		assertThat(evaluation.hits()).hasSize(5);
		assertThat(matchedCodes(evaluation)).containsExactlyInAnyOrder("SCORE_BLOCK", "SCORE_REVIEW");
	}

	@Test
	void mediumScoreReviews() {
		Evaluation evaluation = seedEvaluator.evaluate(vector(Map.of()), 0.7);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.REVIEW);
		assertThat(evaluation.hits()).hasSize(5);
		assertThat(matchedCodes(evaluation)).containsExactly("SCORE_REVIEW");
	}

	@Test
	void velocityBlocksOnALowScore() {
		Evaluation evaluation = seedEvaluator.evaluate(vector(Map.of("tx_count_1h", 6)), 0.2);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.BLOCK);
		assertThat(evaluation.hits()).hasSize(5);
		assertThat(matchedCodes(evaluation)).containsExactly("VELOCITY_1H");
	}

	@Test
	void withoutScoreTheOtherRulesDecide() {
		Evaluation evaluation = seedEvaluator.evaluate(vector(Map.of("amount", 3500000.0, "is_new_device", true)),
				null);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.REVIEW);
		assertThat(evaluation.hits()).hasSize(5);
		assertThat(evaluation.hits()).filteredOn(hit -> hit.ruleCode().startsWith("SCORE_"))
			.extracting(RuleHitResult::ruleCode, RuleHitResult::matched)
			.containsExactlyInAnyOrder(tuple("SCORE_BLOCK", false), tuple("SCORE_REVIEW", false));
		assertThat(matchedCodes(evaluation)).containsExactly("HIGH_AMOUNT_NEW_DEVICE");
	}

	@Test
	void noMatchApproves() {
		Evaluation evaluation = seedEvaluator.evaluate(vector(Map.of()), 0.1);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.APPROVE);
		assertThat(evaluation.hits()).hasSize(5).noneMatch(RuleHitResult::matched);
	}

	@Test
	void shadowHitIsRecordedButDoesNotCount() {
		ActiveRule shadow = RuleFixtures.rule("NIGHT_SHADOW", RuleAction.BLOCK, RuleStatus.SHADOW,
				Map.of("all", List.of(condition("is_night", "=", true))));
		List<ActiveRule> rules = new ArrayList<>(RuleFixtures.seedRules());
		rules.add(shadow);
		RuleEvaluator evaluator = new RuleEvaluator(() -> rules);

		Evaluation evaluation = evaluator.evaluate(vector(Map.of("is_night", true)), 0.1);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.APPROVE);
		assertThat(evaluation.hits()).hasSize(6);
		assertThat(evaluation.hits()).filteredOn(RuleHitResult::matched).singleElement().satisfies(hit -> {
			assertThat(hit.ruleVersionId()).isEqualTo(shadow.ruleVersionId());
			assertThat(hit.ruleCode()).isEqualTo("NIGHT_SHADOW");
			assertThat(hit.action()).isEqualTo(RuleAction.BLOCK);
			assertThat(hit.shadow()).isTrue();
		});
		assertThat(evaluation.hits()).filteredOn(hit -> !hit.ruleCode().equals("NIGHT_SHADOW"))
			.noneMatch(RuleHitResult::shadow);
	}

	@Test
	void hitCarriesTheVersionIdentity() {
		ActiveRule rule = RuleFixtures.seedRules().get(2);
		RuleEvaluator evaluator = new RuleEvaluator(() -> List.of(rule));

		RuleHitResult hit = evaluator.evaluate(vector(Map.of("tx_count_1h", 9)), null).hits().get(0);

		assertThat(hit).isEqualTo(new RuleHitResult(rule.ruleVersionId(), rule.ruleId(), "VELOCITY_1H", 1,
				RuleAction.BLOCK, true, false));
	}

	@ParameterizedTest(name = "{0} {1} {2} on {3} -> {4}")
	@MethodSource("conditions")
	void evaluatesEachOperator(String feature, String op, Object value, Object actual, boolean expected) {
		Map<String, Object> overrides = new HashMap<>();
		Double score = null;
		if (feature.equals("score")) {
			score = (Double) actual;
		}
		else {
			overrides.put(feature, actual);
		}
		FeatureVector features = vector(overrides);

		assertThat(RuleEvaluator.holds(new Condition(feature, op, value), features, score)).isEqualTo(expected);
	}

	static Stream<Arguments> conditions() {
		return Stream.of(
				Arguments.of("tx_count_1h", ">", 5, 6, true),
				Arguments.of("tx_count_1h", ">", 5, 5, false),
				Arguments.of("amount", ">=", 3000000, 3000000.0, true),
				Arguments.of("amount", ">=", 3000000, 2999999.9, false),
				Arguments.of("km_from_home", "<", 10.5, 10.0, true),
				Arguments.of("km_from_home", "<", 10.5, 10.5, false),
				Arguments.of("hour_of_day", "<=", 3, 3, true),
				Arguments.of("hour_of_day", "<=", 3, 4, false),
				Arguments.of("tx_count_1h", "=", 5, 5, true),
				Arguments.of("amount", "=", 5, 5.0, true),
				Arguments.of("amount", "=", 5L, 5.0, true),
				Arguments.of("amount", "=", new BigDecimal("5"), 5.0, true),
				Arguments.of("amount", "=", 5, 5.5, false),
				Arguments.of("category", "=", "travel", "travel", true),
				Arguments.of("category", "=", "travel", "home", false),
				Arguments.of("is_new_device", "!=", true, false, true),
				Arguments.of("is_new_device", "!=", true, true, false),
				Arguments.of("category", "!=", "travel", "home", true),
				Arguments.of("category", "in", List.of("misc_net", "shopping_net"), "shopping_net", true),
				Arguments.of("category", "in", List.of("misc_net", "shopping_net"), "grocery_pos", false),
				Arguments.of("hour_of_day", "in", List.of(0, 1, 2.0), 2, true),
				Arguments.of("hour_of_day", "in", List.of(0, 1, 2.0), 3, false),
				Arguments.of("score", ">=", 0.9, 0.95, true),
				Arguments.of("score", ">=", 0.9, 0.5, false),
				Arguments.of("account_age_days", "<", 30, null, false),
				Arguments.of("account_age_days", "!=", 30, null, false));
	}

	@Test
	void conditionOnScoreNeverHoldsWithoutScore() {
		assertThat(RuleEvaluator.holds(new Condition("score", "<", 0.5), vector(Map.of()), null)).isFalse();
		assertThat(RuleEvaluator.holds(new Condition("score", "!=", 0.5), vector(Map.of()), null)).isFalse();
	}

	private static List<String> matchedCodes(Evaluation evaluation) {
		return evaluation.hits().stream().filter(RuleHitResult::matched).map(RuleHitResult::ruleCode).toList();
	}

}
