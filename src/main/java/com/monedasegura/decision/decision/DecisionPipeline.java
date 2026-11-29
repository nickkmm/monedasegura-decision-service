package com.monedasegura.decision.decision;

import com.monedasegura.decision.customer.Customer;
import com.monedasegura.decision.customer.CustomerRepository;
import com.monedasegura.decision.customer.Device;
import com.monedasegura.decision.customer.DeviceRegistry;
import com.monedasegura.decision.feature.FeatureInput;
import com.monedasegura.decision.feature.FeatureService;
import com.monedasegura.decision.feature.FeatureVector;
import com.monedasegura.decision.model.ModelVersionRepository;
import com.monedasegura.decision.rule.Evaluation;
import com.monedasegura.decision.rule.RuleEvaluator;
import com.monedasegura.decision.rule.RuleHitResult;
import com.monedasegura.decision.scoring.ScoreOutcome;
import com.monedasegura.decision.scoring.ScoringClient;
import com.monedasegura.decision.transaction.Transaction;
import com.monedasegura.decision.transaction.TransactionResult;
import com.monedasegura.decision.transaction.TransactionType;
import com.monedasegura.decision.web.IdempotencyKeyReusedException;
import com.monedasegura.decision.web.NotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * The critical path of {@code POST /transactions} and the only way a transaction is decided: idempotency, customer
 * and device, features, score, rules and verdict, then one database write. Post-commit work listens to
 * {@link TransactionCommittedEvent} and {@link DecisionCommittedEvent}.
 */
@Service
public class DecisionPipeline {

	private static final String CURRENCY = "COP";

	private final TransactionQueries queries;

	private final CustomerRepository customers;

	private final DeviceRegistry devices;

	private final FeatureService featureService;

	private final ScoringClient scoringClient;

	private final ModelVersionRepository modelVersions;

	private final RuleEvaluator ruleEvaluator;

	private final DecisionWriter writer;

	public DecisionPipeline(TransactionQueries queries, CustomerRepository customers, DeviceRegistry devices,
			FeatureService featureService, ScoringClient scoringClient, ModelVersionRepository modelVersions,
			RuleEvaluator ruleEvaluator, DecisionWriter writer) {
		this.queries = queries;
		this.customers = customers;
		this.devices = devices;
		this.featureService = featureService;
		this.scoringClient = scoringClient;
		this.modelVersions = modelVersions;
		this.ruleEvaluator = ruleEvaluator;
		this.writer = writer;
	}

	/**
	 * Decides and stores a transaction, or returns the stored result when {@code idempotencyKey} was seen.
	 * @throws IdempotencyKeyReusedException if the key was stored for a different transaction
	 * @throws NotFoundException if the customer does not exist
	 */
	public Submission submit(TransactionCommand command, String idempotencyKey) {
		long startNanos = System.nanoTime();
		Optional<TransactionResult> stored = queries.replay(idempotencyKey, command);
		if (stored.isPresent()) {
			return new Submission(stored.get(), true);
		}
		Customer customer = customers.findById(command.customerId())
			.orElseThrow(() -> new NotFoundException("Customer " + command.customerId() + " not found"));
		Instant occurredAt = storedInstant((command.occurredAt() != null) ? command.occurredAt() : Instant.now());
		Device device = devices.resolve(command.deviceFingerprint(), command.deviceOs(), occurredAt);
		FeatureVector features = featureService.compute(new FeatureInput(customer.getId(), device.getId(),
				command.type(), command.category(), command.amount(), command.latitude(), command.longitude(),
				command.counterparty(), occurredAt, null));

		Transaction transaction = transaction(command, idempotencyKey, customer, device, occurredAt);
		Decision decision = null;
		List<RuleHitResult> hits = List.of();
		if (command.type() != TransactionType.BALANCE_QUERY) {
			decision = new Decision();
			hits = decide(transaction.getId(), features, decision);
		}
		try {
			writer.write(transaction, decision, hits, startNanos);
		}
		catch (DataIntegrityViolationException ex) {
			// A concurrent request with the same key was stored first: answer with its result.
			return queries.replay(idempotencyKey, command)
				.map(result -> new Submission(result, true))
				.orElseThrow(() -> ex);
		}
		return new Submission(queries.result(transaction.getId()), false);
	}

	/** Postgres keeps microseconds, so instants are stored, and compared, at that precision. */
	static Instant storedInstant(Instant instant) {
		return instant.truncatedTo(ChronoUnit.MICROS);
	}

	private List<RuleHitResult> decide(UUID transactionId, FeatureVector features, Decision decision) {
		Double score = null;
		if (scoringClient.score(transactionId, features) instanceof ScoreOutcome.Scored scored) {
			score = scored.score();
			decision.setScore(BigDecimal.valueOf(scored.score()));
			decision.setModelVersion(modelVersions.findFirstByVersion(scored.modelVersion()).orElse(null));
		}
		else {
			decision.setDegraded(true);
		}
		Evaluation evaluation = ruleEvaluator.evaluate(features, score);
		decision.setKind(DecisionKind.ORIGINAL);
		decision.setVerdict(evaluation.verdict());
		decision.setFeaturesJson(new LinkedHashMap<>(features.asMap()));
		decision.setDecidedAt(storedInstant(Instant.now()));
		return evaluation.hits();
	}

	private static Transaction transaction(TransactionCommand command, String idempotencyKey, Customer customer,
			Device device, Instant occurredAt) {
		Transaction transaction = new Transaction();
		transaction.setId(UUID.randomUUID());
		transaction.setCustomer(customer);
		transaction.setDevice(device);
		transaction.setType(command.type());
		transaction.setCategory(command.category());
		transaction.setAmount(command.amount().setScale(0));
		transaction.setCurrency(CURRENCY);
		transaction.setLatitude(command.latitude());
		transaction.setLongitude(command.longitude());
		transaction.setCounterparty(command.counterparty());
		transaction.setSource(command.source());
		transaction.setScenario(command.scenario());
		transaction.setIdempotencyKey(idempotencyKey);
		transaction.setOccurredAt(occurredAt);
		return transaction;
	}

}
