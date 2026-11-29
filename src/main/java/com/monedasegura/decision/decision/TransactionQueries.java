package com.monedasegura.decision.decision;

import com.monedasegura.decision.cases.FraudCase;
import com.monedasegura.decision.cases.FraudCaseRepository;
import com.monedasegura.decision.customer.CustomerMasker;
import com.monedasegura.decision.transaction.Transaction;
import com.monedasegura.decision.transaction.TransactionDetail;
import com.monedasegura.decision.transaction.TransactionRepository;
import com.monedasegura.decision.transaction.TransactionResponse;
import com.monedasegura.decision.transaction.TransactionResult;
import com.monedasegura.decision.web.IdempotencyKeyReusedException;
import com.monedasegura.decision.web.NotFoundException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads stored transactions and their decisions back in the contract's shapes. It writes nothing.
 */
@Service
@Transactional(readOnly = true)
public class TransactionQueries {

	static final String KEY_REUSED = "The Idempotency-Key was already used for a different transaction";

	private final TransactionRepository transactions;

	private final DecisionRepository decisions;

	private final DecisionRuleHitRepository ruleHits;

	private final FraudCaseRepository cases;

	public TransactionQueries(TransactionRepository transactions, DecisionRepository decisions,
			DecisionRuleHitRepository ruleHits, FraudCaseRepository cases) {
		this.transactions = transactions;
		this.decisions = decisions;
		this.ruleHits = ruleHits;
		this.cases = cases;
	}

	/**
	 * The stored result of {@code idempotencyKey}, empty if the key is new.
	 * @throws IdempotencyKeyReusedException if the key was stored for a different transaction
	 */
	public Optional<TransactionResult> replay(String idempotencyKey, TransactionCommand command) {
		return transactions.findByIdempotencyKey(idempotencyKey).map(stored -> {
			if (!sameTransaction(stored, command)) {
				throw new IdempotencyKeyReusedException(KEY_REUSED);
			}
			return result(stored);
		});
	}

	public TransactionResult result(UUID transactionId) {
		return result(find(transactionId));
	}

	public TransactionDetail detail(UUID transactionId) {
		Transaction transaction = find(transactionId);
		List<Decision> stored = new ArrayList<>(decisions.findByTransactionIdOrderByDecidedAtAsc(transactionId));
		// The sort is stable: the re-evaluations keep their decided_at order after the original.
		stored.sort(Comparator.comparing(decision -> decision.getKind() != DecisionKind.ORIGINAL));
		return new TransactionDetail(TransactionResponse.from(transaction),
				CustomerMasker.mask(transaction.getCustomer()), stored.stream().map(this::response).toList());
	}

	private Transaction find(UUID transactionId) {
		return transactions.findById(transactionId)
			.orElseThrow(() -> new NotFoundException("Transaction " + transactionId + " not found"));
	}

	private TransactionResult result(Transaction transaction) {
		DecisionResponse decision = decisions
			.findFirstByTransactionIdAndKind(transaction.getId(), DecisionKind.ORIGINAL)
			.map(this::response)
			.orElse(null);
		return new TransactionResult(TransactionResponse.from(transaction), decision);
	}

	/** The contract's {@code Decision} for a stored decision, with its features, rule hits and case id. */
	public DecisionResponse response(Decision decision) {
		List<RuleHitResponse> hits = ruleHits.findWithRuleByDecisionId(decision.getId())
			.stream()
			.map(hit -> new RuleHitResponse(hit.getRuleVersion().getRule().getId(),
					hit.getRuleVersion().getRule().getCode(), hit.getRuleVersion().getVersion(),
					hit.getRuleVersion().getAction(), hit.isMatched(), hit.isShadow()))
			.toList();
		UUID caseId = cases.findByDecisionId(decision.getId()).map(FraudCase::getId).orElse(null);
		return new DecisionResponse(decision.getId(), decision.getTransaction().getId(), decision.getKind(),
				decision.getVerdict(), (decision.getScore() != null) ? decision.getScore().doubleValue() : null,
				(decision.getModelVersion() != null) ? decision.getModelVersion().getVersion() : null,
				decision.isDegraded(), decision.getFeaturesJson(), hits, decision.getLatencyMs(),
				decision.getDecidedAt(), caseId);
	}

	// currency, deviceOs, source and scenario are not compared; occurredAt only when the command gives one.
	private static boolean sameTransaction(Transaction stored, TransactionCommand command) {
		String fingerprint = (stored.getDevice() != null) ? stored.getDevice().getFingerprint() : null;
		return stored.getCustomer().getId().equals(command.customerId())
				&& Objects.equals(fingerprint, command.deviceFingerprint()) && stored.getType() == command.type()
				&& stored.getAmount().compareTo(command.amount()) == 0 && stored.getLatitude() == command.latitude()
				&& stored.getLongitude() == command.longitude()
				&& Objects.equals(stored.getCategory(), command.category())
				&& Objects.equals(stored.getCounterparty(), command.counterparty())
				&& (command.occurredAt() == null
						|| stored.getOccurredAt().equals(DecisionPipeline.storedInstant(command.occurredAt())));
	}

}
