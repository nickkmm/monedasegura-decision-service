package com.monedasegura.decision.rule;

import com.monedasegura.decision.decision.Verdict;
import java.util.List;

/**
 * The verdict of the rules, with one hit per evaluated rule version.
 */
public record Evaluation(Verdict verdict, List<RuleHitResult> hits) {

	public Evaluation {
		hits = List.copyOf(hits);
	}

}
