package com.monedasegura.decision.cases;

import com.monedasegura.decision.customer.SessionEventRepository;
import com.monedasegura.decision.customer.SessionEventResponse;
import com.monedasegura.decision.decision.TransactionQueries;
import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.transaction.Transaction;
import com.monedasegura.decision.transaction.TransactionRepository;
import com.monedasegura.decision.transaction.TransactionResponse;
import com.monedasegura.decision.web.BusinessForbiddenException;
import com.monedasegura.decision.web.ConflictException;
import com.monedasegura.decision.web.NotFoundException;
import com.monedasegura.decision.web.PageParams;
import com.monedasegura.decision.web.PageResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The case queue and lifecycle of model.md section 7. Take and resolve are conditional updates, so concurrent
 * requests change a case at most once. Resolving only labels the case: its transaction and decision are untouched.
 */
@Service
public class CaseService {

	private static final Duration SESSION_WINDOW = Duration.ofHours(24);

	private final FraudCaseRepository cases;

	private final TransactionRepository transactions;

	private final SessionEventRepository sessionEvents;

	private final TransactionQueries queries;

	public CaseService(FraudCaseRepository cases, TransactionRepository transactions,
			SessionEventRepository sessionEvents, TransactionQueries queries) {
		this.cases = cases;
		this.transactions = transactions;
		this.sessionEvents = sessionEvents;
		this.queries = queries;
	}

	@Transactional(readOnly = true)
	public PageResponse<CaseSummaryResponse> queue(Collection<CaseStatus> statuses, Collection<Verdict> verdicts,
			boolean assignedToMe, UUID me, PageParams page) {
		Page<FraudCase> found = cases.findQueue(statuses, verdicts, assignedToMe, me, page.toPageable());
		return new PageResponse<>(page.page(), page.size(), found.getTotalElements(),
				found.getContent().stream().map(CaseSummaryResponse::from).toList());
	}

	@Transactional(readOnly = true)
	public CaseDetailResponse detail(UUID caseId) {
		FraudCase fraudCase = find(caseId);
		Transaction transaction = fraudCase.getDecision().getTransaction();
		UUID customerId = transaction.getCustomer().getId();
		Instant occurredAt = transaction.getOccurredAt();
		List<TransactionResponse> recentTransactions = transactions
			.findTop10ByCustomerIdAndOccurredAtBeforeOrderByOccurredAtDesc(customerId, occurredAt)
			.stream()
			.map(TransactionResponse::from)
			.toList();
		List<SessionEventResponse> recentSessionEvents = sessionEvents
			.findInWindow(customerId, occurredAt.minus(SESSION_WINDOW), occurredAt)
			.stream()
			.map(SessionEventResponse::from)
			.toList();
		return CaseDetailResponse.of(CaseSummaryResponse.from(fraudCase), fraudCase.getNotes(),
				TransactionResponse.from(transaction), queries.response(fraudCase.getDecision()), recentTransactions,
				recentSessionEvents);
	}

	@Transactional
	public CaseSummaryResponse take(UUID caseId, UUID me) {
		if (cases.take(caseId, me) == 0) {
			find(caseId);
			throw new ConflictException("Case " + caseId + " is not OPEN");
		}
		return CaseSummaryResponse.from(find(caseId));
	}

	// When the update matches nothing, the 404, 409 and 403 checks run in that order to explain why.
	@Transactional
	public CaseSummaryResponse resolve(UUID caseId, ResolveCaseRequest request, UUID me) {
		if (cases.resolve(caseId, me, request.label(), request.notes(), Instant.now()) == 0) {
			FraudCase fraudCase = find(caseId);
			if (fraudCase.getStatus() != CaseStatus.IN_REVIEW) {
				throw new ConflictException("Case " + caseId + " is not IN_REVIEW");
			}
			throw new BusinessForbiddenException("Only the assigned analyst can resolve case " + caseId);
		}
		return CaseSummaryResponse.from(find(caseId));
	}

	private FraudCase find(UUID caseId) {
		return cases.findWithDetailsById(caseId)
			.orElseThrow(() -> new NotFoundException("Case " + caseId + " not found"));
	}

}
