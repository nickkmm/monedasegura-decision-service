package com.monedasegura.decision.rule;

import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.feature.FeatureCatalog;
import com.monedasegura.decision.feature.FeatureVector;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Evaluates every {@code ACTIVE} and {@code SHADOW} rule version and computes the verdict of model.md §5:
 * the most severe action among the matched {@code ACTIVE} versions, {@code APPROVE} if none. It reads only
 * the rule source and writes nothing.
 */
@Service
public class RuleEvaluator {

	private final ActiveRuleSource rules;

	public RuleEvaluator(ActiveRuleSource rules) {
		this.rules = rules;
	}

	/**
	 * @param score the model score, or null when scoring did not respond: conditions on {@code score} then
	 * never hold
	 */
	public Evaluation evaluate(FeatureVector features, Double score) {
		Verdict verdict = Verdict.APPROVE;
		List<RuleHitResult> hits = new ArrayList<>();
		for (ActiveRule rule : rules.rules()) {
			boolean matched = matches(rule.condition(), features.asMap(), score);
			boolean shadow = rule.status() == RuleStatus.SHADOW;
			hits.add(new RuleHitResult(rule.ruleVersionId(), rule.ruleId(), rule.ruleCode(), rule.version(),
					rule.action(), matched, shadow));
			if (matched && !shadow) {
				verdict = Severity.max(verdict, Severity.toVerdict(rule.action()));
			}
		}
		return new Evaluation(verdict, hits);
	}

	/** Whether every condition of {@code conditions} holds for the feature values and the score. */
	static boolean matches(ConditionSet conditions, Map<String, Object> features, Double score) {
		return conditions.all().stream().allMatch(condition -> holds(condition, features, score));
	}

	static boolean holds(Condition condition, FeatureVector features, Double score) {
		return holds(condition, features.asMap(), score);
	}

	/** A condition on a null value (a missing score or feature) never holds. */
	static boolean holds(Condition condition, Map<String, Object> features, Double score) {
		Object actual = FeatureCatalog.SCORE.equals(condition.feature()) ? score : features.get(condition.feature());
		if (actual == null) {
			return false;
		}
		Object expected = condition.value();
		return switch (condition.op()) {
			case Operators.GT -> ordered(actual, expected) && compare(actual, expected) > 0;
			case Operators.GTE -> ordered(actual, expected) && compare(actual, expected) >= 0;
			case Operators.LT -> ordered(actual, expected) && compare(actual, expected) < 0;
			case Operators.LTE -> ordered(actual, expected) && compare(actual, expected) <= 0;
			case Operators.EQ -> same(actual, expected);
			case Operators.NE -> !same(actual, expected);
			case Operators.IN -> expected instanceof List<?> list && list.stream().anyMatch(item -> same(actual, item));
			default -> false;
		};
	}

	private static boolean ordered(Object actual, Object expected) {
		return actual instanceof Number && expected instanceof Number;
	}

	private static int compare(Object actual, Object expected) {
		return Double.compare(((Number) actual).doubleValue(), ((Number) expected).doubleValue());
	}

	private static boolean same(Object actual, Object expected) {
		if (actual instanceof Number a && expected instanceof Number e) {
			return a.doubleValue() == e.doubleValue();
		}
		return Objects.equals(actual, expected);
	}

}
