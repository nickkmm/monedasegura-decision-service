package com.monedasegura.decision.decision;

import com.monedasegura.decision.cases.CaseStatus;
import com.monedasegura.decision.cases.FraudCase;
import com.monedasegura.decision.cases.FraudCaseRepository;
import com.monedasegura.decision.rule.RuleHitResult;
import com.monedasegura.decision.rule.RuleVersionRepository;
import com.monedasegura.decision.transaction.Transaction;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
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
		store(decision, hits, startNanos, true);
	}

	/**
	 * Stores {@code reevaluation} as the REEVALUATION of the ORIGINAL decision {@code originalId}, with a copy of
	 * its features, unless its transaction already has one. The lock on the original row serializes concurrent
	 * calls, so a transaction gets at most one REEVALUATION. A case is opened only if the transaction has none yet.
	 * @param startNanos {@link System#nanoTime()} at the start of the re-evaluation, for {@code latency_ms}
	 * @return whether the re-evaluation was stored
	 */
	@Transactional
	public boolean writeReevaluation(UUID originalId, Decision reevaluation, List<RuleHitResult> hits,
			long startNanos) {
		Decision original = decisions.lockById(originalId).orElse(null);
		if (original == null) {
			return false;
		}
		UUID transactionId = original.getTransaction().getId();
		if (decisions.existsByTransactionIdAndKind(transactionId, DecisionKind.REEVALUATION)) {
			return false;
		}
		reevaluation.setTransaction(original.getTransaction());
		reevaluation.setFeaturesJson(new LinkedHashMap<>(original.getFeaturesJson()));
		store(reevaluation, hits, startNanos, !cases.existsByDecisionTransactionId(transactionId));
		return true;
	}

	private void store(Decision decision, List<RuleHitResult> hits, long startNanos, boolean mayOpenCase) {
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
		if (decision.getVerdict() != Verdict.APPROVE && mayOpenCase) {
			FraudCase fraudCase = new FraudCase();
			fraudCase.setDecision(decision);
			fraudCase.setStatus(CaseStatus.OPEN);
			fraudCase.setOpenedAt(decision.getDecidedAt());
			cases.save(fraudCase);
		}
		events.publishEvent(new DecisionCommittedEvent(decision.getId()));
	}

}
