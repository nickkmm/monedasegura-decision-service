package com.monedasegura.decision.rule;

import com.monedasegura.decision.decision.Verdict;
import java.util.Comparator;

/**
 * The severity order of verdicts ({@code APPROVE < REVIEW < BLOCK}) and rule actions ({@code REVIEW < BLOCK}).
 */
public final class Severity {

	public static final Comparator<Verdict> VERDICT_ORDER = Comparator.comparingInt(Severity::rank);

	public static final Comparator<RuleAction> ACTION_ORDER = Comparator
		.comparingInt(action -> rank(toVerdict(action)));

	private Severity() {
	}

	public static Verdict toVerdict(RuleAction action) {
		return switch (action) {
			case REVIEW -> Verdict.REVIEW;
			case BLOCK -> Verdict.BLOCK;
		};
	}

	public static Verdict max(Verdict first, Verdict second) {
		return VERDICT_ORDER.compare(first, second) >= 0 ? first : second;
	}

	private static int rank(Verdict verdict) {
		return switch (verdict) {
			case APPROVE -> 0;
			case REVIEW -> 1;
			case BLOCK -> 2;
		};
	}

}
