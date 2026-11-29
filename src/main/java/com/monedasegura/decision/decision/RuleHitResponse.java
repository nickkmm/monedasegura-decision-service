package com.monedasegura.decision.decision;

import com.monedasegura.decision.rule.RuleAction;
import java.util.UUID;

/** The contract's {@code RuleHit}. */
public record RuleHitResponse(UUID ruleId, String ruleCode, int version, RuleAction action, boolean matched,
		boolean shadow) {

}
