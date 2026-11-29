package com.monedasegura.decision.decision;

import com.monedasegura.decision.feature.FeatureVector;
import com.monedasegura.decision.model.ModelVersionRepository;
import com.monedasegura.decision.rule.Evaluation;
import com.monedasegura.decision.rule.RuleEvaluator;
import com.monedasegura.decision.scoring.ScoreOutcome;
import com.monedasegura.decision.scoring.ScoringClient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Re-scores a degraded ORIGINAL decision from its stored {@code features_json}, re-runs the rules and stores the
 * result as a new REEVALUATION decision (architecture.md, flow A). The original row is never changed. It is
 * idempotent: a transaction gets at most one REEVALUATION, however often it is called and from how many threads.
 */
@Service
public class ReevaluationService {

	private static final Logger log = LoggerFactory.getLogger(ReevaluationService.class);

	private final DecisionRepository decisions;

	private final ScoringClient scoringClient;

	private final ModelVersionRepository modelVersions;

	private final RuleEvaluator ruleEvaluator;

	private final DecisionWriter writer;

	public ReevaluationService(DecisionRepository decisions, ScoringClient scoringClient,
			ModelVersionRepository modelVersions, RuleEvaluator ruleEvaluator, DecisionWriter writer) {
		this.decisions = decisions;
		this.scoringClient = scoringClient;
		this.modelVersions = modelVersions;
		this.ruleEvaluator = ruleEvaluator;
		this.writer = writer;
	}

	/**
	 * Re-evaluates the decision if it is a degraded ORIGINAL whose transaction has no REEVALUATION yet, and does
	 * nothing otherwise. While scoring is still unavailable it stores nothing, so a later call can retry. Call it
	 * outside a database transaction: the scoring call must not hold a connection.
	 */
	public void reevaluate(UUID decisionId) {
		long startNanos = System.nanoTime();
		Decision original = decisions.findWithTransactionAndModelById(decisionId).orElse(null);
		if (original == null || original.getKind() != DecisionKind.ORIGINAL || !original.isDegraded()) {
			return;
		}
		UUID transactionId = original.getTransaction().getId();
		if (decisions.existsByTransactionIdAndKind(transactionId, DecisionKind.REEVALUATION)) {
			return;
		}
		FeatureVector features = FeatureVector.of(original.getFeaturesJson());
		if (!(scoringClient.score(transactionId, features) instanceof ScoreOutcome.Scored scored)) {
			log.info("Scoring is still unavailable: decision {} is not re-evaluated yet", decisionId);
			return;
		}
		Evaluation evaluation = ruleEvaluator.evaluate(features, scored.score());
		Decision reevaluation = new Decision();
		reevaluation.setKind(DecisionKind.REEVALUATION);
		reevaluation.setVerdict(evaluation.verdict());
		reevaluation.setScore(BigDecimal.valueOf(scored.score()));
		reevaluation.setModelVersion(modelVersions.findFirstByVersion(scored.modelVersion()).orElse(null));
		reevaluation.setDegraded(false);
		reevaluation.setDecidedAt(DecisionPipeline.storedInstant(Instant.now()));
		if (writer.writeReevaluation(decisionId, reevaluation, evaluation.hits(), startNanos)) {
			log.info("Decision {} was re-evaluated as {} ({})", decisionId, reevaluation.getId(),
					reevaluation.getVerdict());
		}
	}

}
