package com.monedasegura.decision.cases;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.monedasegura.decision.customer.CustomerResponse;
import com.monedasegura.decision.customer.SessionEventResponse;
import com.monedasegura.decision.decision.DecisionResponse;
import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.rbac.UserRef;
import com.monedasegura.decision.transaction.TransactionResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The contract's {@code CaseDetail}: the {@code CaseSummary} fields plus {@code notes} (null, not absent), the
 * transaction, its decision and the customer's recent activity.
 */
public record CaseDetailResponse(UUID id, CaseStatus status, CaseLabel label, Verdict verdict, Double score,
		boolean degraded, long amount, @JsonInclude(JsonInclude.Include.NON_NULL) String category,
		CustomerResponse customer, UserRef assignedTo, Instant openedAt, Instant resolvedAt, String notes,
		TransactionResponse transaction, DecisionResponse decision, List<TransactionResponse> recentTransactions,
		List<SessionEventResponse> recentSessionEvents) {

	public static CaseDetailResponse of(CaseSummaryResponse summary, String notes, TransactionResponse transaction,
			DecisionResponse decision, List<TransactionResponse> recentTransactions,
			List<SessionEventResponse> recentSessionEvents) {
		return new CaseDetailResponse(summary.id(), summary.status(), summary.label(), summary.verdict(),
				summary.score(), summary.degraded(), summary.amount(), summary.category(), summary.customer(),
				summary.assignedTo(), summary.openedAt(), summary.resolvedAt(), notes, transaction, decision,
				recentTransactions, recentSessionEvents);
	}

	public CaseDetailResponse withoutScenario() {
		return new CaseDetailResponse(id, status, label, verdict, score, degraded, amount, category, customer,
				assignedTo, openedAt, resolvedAt, notes, transaction.withoutScenario(), decision,
				recentTransactions.stream().map(TransactionResponse::withoutScenario).toList(), recentSessionEvents);
	}

}
