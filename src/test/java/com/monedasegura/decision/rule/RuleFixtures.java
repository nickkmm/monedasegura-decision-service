package com.monedasegura.decision.rule;

import com.monedasegura.decision.feature.FeatureVector;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Feature vectors with neutral values and the seed rules of V2__seed_rbac_and_rules.sql.
 */
final class RuleFixtures {

	static final Map<String, Map<String, Object>> SEED_CONDITIONS = Map.of(
			"SCORE_BLOCK", Map.of("all", List.of(condition("score", ">=", 0.9))),
			"SCORE_REVIEW", Map.of("all", List.of(condition("score", ">=", 0.6))),
			"VELOCITY_1H", Map.of("all", List.of(condition("tx_count_1h", ">", 5))),
			"HIGH_AMOUNT_NEW_DEVICE", Map.of("all",
					List.of(condition("amount", ">=", 3000000), condition("is_new_device", "=", true))),
			"ATO_FAILED_LOGINS", Map.of("all",
					List.of(condition("failed_logins_1h", ">=", 3), condition("is_new_device", "=", true))));

	private static final Map<String, RuleAction> SEED_ACTIONS = Map.of("SCORE_BLOCK", RuleAction.BLOCK,
			"SCORE_REVIEW", RuleAction.REVIEW, "VELOCITY_1H", RuleAction.BLOCK, "HIGH_AMOUNT_NEW_DEVICE",
			RuleAction.REVIEW, "ATO_FAILED_LOGINS", RuleAction.BLOCK);

	private static final List<String> SEED_CODES = List.of("SCORE_BLOCK", "SCORE_REVIEW", "VELOCITY_1H",
			"HIGH_AMOUNT_NEW_DEVICE", "ATO_FAILED_LOGINS");

	private RuleFixtures() {
	}

	static Map<String, Object> condition(String feature, String op, Object value) {
		return Map.of("feature", feature, "op", op, "value", value);
	}

	static List<ActiveRule> seedRules() {
		return SEED_CODES.stream()
			.map(code -> rule(code, SEED_ACTIONS.get(code), RuleStatus.ACTIVE, SEED_CONDITIONS.get(code)))
			.toList();
	}

	static ActiveRule rule(String code, RuleAction action, RuleStatus status, Map<String, Object> condition) {
		return new ActiveRule(UUID.randomUUID(), UUID.randomUUID(), code, 1, action, status,
				ConditionSet.from(condition));
	}

	/** A vector with neutral values, with the given overrides. */
	static FeatureVector vector(Map<String, Object> overrides) {
		Map<String, Object> values = new HashMap<>();
		values.put("amount", 100000.0);
		values.put("amount_vs_avg_30d", 1.0);
		values.put("spend_24h", 0.0);
		values.put("tx_count_5m", 0);
		values.put("tx_count_1h", 0);
		values.put("same_amount_counterparty_10m", 0);
		values.put("minutes_since_prev", 10080.0);
		values.put("km_from_home", 0.0);
		values.put("km_from_prev", 0.0);
		values.put("implied_speed_kmh", 0.0);
		values.put("hour_of_day", 10);
		values.put("is_night", false);
		values.put("category", "grocery_pos");
		values.put("is_new_device", false);
		values.put("device_age_days", 100.0);
		values.put("customers_on_device", 1);
		values.put("failed_logins_1h", 0);
		values.put("password_changed_24h", false);
		values.put("account_age_days", 365.0);
		values.putAll(overrides);
		return FeatureVector.of(values);
	}

}
