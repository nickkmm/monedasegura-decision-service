package com.monedasegura.decision.rule;

import java.util.UUID;

/**
 * An immutable snapshot of an evaluable ({@code ACTIVE} or {@code SHADOW}) rule version, detached from JPA.
 */
public record ActiveRule(UUID ruleVersionId, UUID ruleId, String ruleCode, int version, RuleAction action,
		RuleStatus status, ConditionSet condition) {

}
