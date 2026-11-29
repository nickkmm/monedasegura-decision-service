package com.monedasegura.decision.rule;

import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.decision.Verdict;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SeverityTests {

	@Test
	void ordersVerdicts() {
		assertThat(Stream.of(Verdict.BLOCK, Verdict.APPROVE, Verdict.REVIEW).sorted(Severity.VERDICT_ORDER))
			.containsExactly(Verdict.APPROVE, Verdict.REVIEW, Verdict.BLOCK);
		assertThat(Severity.max(Verdict.APPROVE, Verdict.REVIEW)).isEqualTo(Verdict.REVIEW);
		assertThat(Severity.max(Verdict.BLOCK, Verdict.REVIEW)).isEqualTo(Verdict.BLOCK);
		assertThat(Severity.max(Verdict.APPROVE, Verdict.APPROVE)).isEqualTo(Verdict.APPROVE);
	}

	@Test
	void ordersActions() {
		assertThat(Severity.ACTION_ORDER.compare(RuleAction.BLOCK, RuleAction.REVIEW)).isPositive();
		assertThat(List.of(RuleAction.BLOCK, RuleAction.REVIEW).stream().sorted(Severity.ACTION_ORDER))
			.containsExactly(RuleAction.REVIEW, RuleAction.BLOCK);
	}

	@Test
	void convertsActionsToVerdicts() {
		assertThat(Severity.toVerdict(RuleAction.REVIEW)).isEqualTo(Verdict.REVIEW);
		assertThat(Severity.toVerdict(RuleAction.BLOCK)).isEqualTo(Verdict.BLOCK);
	}

}
