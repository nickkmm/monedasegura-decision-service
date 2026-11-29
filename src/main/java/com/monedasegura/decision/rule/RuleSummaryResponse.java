package com.monedasegura.decision.rule;

import java.util.UUID;

/** The contract's {@code RuleSummary}. */
public record RuleSummaryResponse(UUID id, String code, String name, String description,
		RuleVersionResponse activeVersion, RuleVersionResponse latestVersion) {
}
