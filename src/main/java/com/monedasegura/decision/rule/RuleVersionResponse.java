package com.monedasegura.decision.rule;

import com.monedasegura.decision.rbac.UserRef;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** The contract's {@code RuleVersion}. */
public record RuleVersionResponse(UUID ruleId, int version, Map<String, Object> condition, RuleAction action,
		RuleStatus status, UserRef createdBy, Instant createdAt, UserRef approvedBy, Instant approvedAt,
		String rejectionReason, ShadowStats shadowStats, Map<String, Object> backtest) {
}
