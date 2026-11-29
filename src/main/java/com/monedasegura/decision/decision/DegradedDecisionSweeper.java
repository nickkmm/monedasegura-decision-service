package com.monedasegura.decision.decision;

import com.monedasegura.decision.scoring.ScoringHealth;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/**
 * Catches the degraded decisions whose Kafka event was lost or consumed while scoring was down: once the
 * scoring-service is UP with a model, it re-evaluates up to 200 of the last 7 days, oldest first.
 */
@Component
public class DegradedDecisionSweeper {

	private static final int BATCH = 200;

	private static final Duration WINDOW = Duration.ofDays(7);

	private static final Logger log = LoggerFactory.getLogger(DegradedDecisionSweeper.class);

	private final DecisionRepository decisions;

	private final ReevaluationService reevaluation;

	private final ScoringHealth scoringHealth;

	public DegradedDecisionSweeper(DecisionRepository decisions, ReevaluationService reevaluation,
			ScoringHealth scoringHealth) {
		this.decisions = decisions;
		this.reevaluation = reevaluation;
		this.scoringHealth = scoringHealth;
	}

	public void sweep() {
		ScoringHealth.Snapshot health = scoringHealth.snapshot();
		if (!"UP".equals(health.status()) || health.activeModel() == null) {
			return;
		}
		for (UUID decisionId : decisions.findDegradedWithoutReevaluation(Instant.now().minus(WINDOW),
				Limit.of(BATCH))) {
			try {
				reevaluation.reevaluate(decisionId);
			}
			catch (RuntimeException ex) {
				log.warn("Re-evaluating decision {} failed", decisionId, ex);
			}
		}
	}

}
