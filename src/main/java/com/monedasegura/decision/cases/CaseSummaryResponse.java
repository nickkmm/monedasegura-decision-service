package com.monedasegura.decision.cases;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.monedasegura.decision.customer.CustomerMasker;
import com.monedasegura.decision.customer.CustomerResponse;
import com.monedasegura.decision.decision.Decision;
import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.rbac.UserRef;
import com.monedasegura.decision.transaction.Transaction;
import java.time.Instant;
import java.util.UUID;

/**
 * The contract's {@code CaseSummary}: {@code label}, {@code score}, {@code assignedTo} and {@code resolvedAt} are
 * null, not absent.
 */
public record CaseSummaryResponse(UUID id, CaseStatus status, CaseLabel label, Verdict verdict, Double score,
		boolean degraded, long amount, @JsonInclude(JsonInclude.Include.NON_NULL) String category,
		CustomerResponse customer, UserRef assignedTo, Instant openedAt, Instant resolvedAt) {

	/** Reads the case's decision, transaction, customer and assignee: fetch them with the case. */
	public static CaseSummaryResponse from(FraudCase fraudCase) {
		Decision decision = fraudCase.getDecision();
		Transaction transaction = decision.getTransaction();
		return new CaseSummaryResponse(fraudCase.getId(), fraudCase.getStatus(), fraudCase.getLabel(),
				decision.getVerdict(), (decision.getScore() != null) ? decision.getScore().doubleValue() : null,
				decision.isDegraded(), transaction.getAmount().longValueExact(), transaction.getCategory(),
				CustomerMasker.mask(transaction.getCustomer()), UserRef.of(fraudCase.getAssignedTo()),
				fraudCase.getOpenedAt(), fraudCase.getResolvedAt());
	}

}
