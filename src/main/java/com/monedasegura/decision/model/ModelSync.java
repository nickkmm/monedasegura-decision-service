package com.monedasegura.decision.model;

import com.monedasegura.decision.scoring.ActivationOutcome;
import com.monedasegura.decision.scoring.HealthOutcome;
import com.monedasegura.decision.scoring.ScoringHealth;
import com.monedasegura.decision.scoring.ScoringModelClient;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Checks the scoring-service's {@code /health} and, when it serves another version than the {@code ACTIVE} row (for
 * example none after a restart), sends that row again with {@code PUT /active-model}. It never throws.
 */
@Component
public class ModelSync {

	private static final Logger log = LoggerFactory.getLogger(ModelSync.class);

	private final ScoringModelClient scoringModelClient;

	private final ScoringHealth scoringHealth;

	private final ModelVersionRepository models;

	public ModelSync(ScoringModelClient scoringModelClient, ScoringHealth scoringHealth,
			ModelVersionRepository models) {
		this.scoringModelClient = scoringModelClient;
		this.scoringHealth = scoringHealth;
		this.models = models;
	}

	public void sync() {
		try {
			HealthOutcome health = scoringModelClient.health();
			Instant checkedAt = Instant.now();
			if (health instanceof HealthOutcome.Unreachable unreachable) {
				scoringHealth.record(ScoringHealth.UNREACHABLE, null, checkedAt);
				log.warn("The scoring-service health check failed: {}", unreachable.detail());
				return;
			}
			HealthOutcome.Reported reported = (HealthOutcome.Reported) health;
			scoringHealth.record(reported.status(), reported.activeModel(), checkedAt);
			Optional<ModelVersion> active = models.findFirstByStatusOrderByTrainedAtDesc(ModelStatus.ACTIVE);
			if (active.isEmpty() || Objects.equals(active.get().getVersion(), reported.activeModel())) {
				return;
			}
			ModelVersion model = active.get();
			log.info("The scoring-service serves {} but {} is ACTIVE: sending it again", reported.activeModel(),
					model.getVersion());
			ActivationOutcome outcome = scoringModelClient.setActiveModel(model.getVersion(), model.getArtifactUri(),
					model.getArtifactSha256());
			if (outcome instanceof ActivationOutcome.Failed failed) {
				log.warn("The scoring-service could not load {} ({}): {}", model.getVersion(), failed.reason(),
						failed.detail());
			}
		}
		catch (RuntimeException ex) {
			log.warn("Model sync failed", ex);
		}
	}

}
