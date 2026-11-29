package com.monedasegura.decision.decision;

import com.monedasegura.decision.cases.CaseStatus;
import com.monedasegura.decision.cases.FraudCase;
import com.monedasegura.decision.cases.FraudCaseRepository;
import com.monedasegura.decision.rule.RuleHitResult;
import com.monedasegura.decision.rule.RuleVersionRepository;
import com.monedasegura.decision.transaction.Transaction;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Step 3 of the write order (features.md): the transaction, its decision, the rule hits and the case in one
 * database transaction. The events it publishes reach {@code AFTER_COMMIT} listeners only if that commits.
 */
@Component
public class DecisionWriter {

	private final EntityManager entityManager;

	private final DecisionRepository decisions;

	private final DecisionRuleHitRepository ruleHits;

	private final FraudCaseRepository cases;

	private final RuleVersionRepository ruleVersions;

	private final ApplicationEventPublisher events;

	public DecisionWriter(EntityManager entityManager, DecisionRepository decisions,
			DecisionRuleHitRepository ruleHits, FraudCaseRepository cases, RuleVersionRepository ruleVersions,
			ApplicationEventPublisher events) {
		this.entityManager = entityManager;
		this.decisions = decisions;
		this.ruleHits = ruleHits;
		this.cases = cases;
		this.ruleVersions = ruleVersions;
		this.events = events;
	}

	/**
	 * @param decision the decision to store, or null for a transaction that is not decided
	 * @param startNanos {@link System#nanoTime()} at the start of the request, for {@code latency_ms}
	 */
	@Transactional
	public void write(Transaction transaction, Decision decision, List<RuleHitResult> hits, long startNanos) {
		// persist, not save: the id is assigned, so save would merge (a SELECT first).
		entityManager.persist(transaction);
		events.publishEvent(new TransactionCommittedEvent(transaction.getId(), transaction.getCustomer().getId(),
				transaction.getType(), transaction.getAmount(), transaction.getCounterparty(),
				transaction.getLatitude(), transaction.getLongitude(), transaction.getOccurredAt()));
		if (decision == null) {
			return;
		}
		decision.setTransaction(transaction);
		// The inserts run at the commit; all that is left after this line is queuing them.
		decision.setLatencyMs((int) ((System.nanoTime() - startNanos) / 1_000_000));
		decisions.save(decision);
		for (RuleHitResult result : hits) {
			DecisionRuleHit hit = new DecisionRuleHit();
			hit.setDecision(decision);
			hit.setRuleVersion(ruleVersions.getReferenceById(result.ruleVersionId()));
			hit.setMatched(result.matched());
			hit.setShadow(result.shadow());
			ruleHits.save(hit);
		}
		if (decision.getVerdict() != Verdict.APPROVE) {
			FraudCase fraudCase = new FraudCase();
			fraudCase.setDecision(decision);
			fraudCase.setStatus(CaseStatus.OPEN);
			fraudCase.setOpenedAt(decision.getDecidedAt());
			cases.save(fraudCase);
		}
		events.publishEvent(new DecisionCommittedEvent(decision.getId()));
	}

}
