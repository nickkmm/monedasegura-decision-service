package com.monedasegura.decision.rule;

import java.util.List;
import java.util.UUID;

/** The contract's {@code RuleDetail}: a {@code RuleSummary} plus every version, newest first. */
public record RuleDetailResponse(UUID id, String code, String name, String description,
		RuleVersionResponse activeVersion, RuleVersionResponse latestVersion, List<RuleVersionResponse> versions) {
}
