package com.monedasegura.decision.rule;

import java.util.UUID;

/**
 * The outcome of one rule version in one evaluation, matched or not.
 */
public record RuleHitResult(UUID ruleVersionId, UUID ruleId, String ruleCode, int version, RuleAction action,
		boolean matched, boolean shadow) {

}
