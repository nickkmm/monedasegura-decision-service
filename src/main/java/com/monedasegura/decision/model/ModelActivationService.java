package com.monedasegura.decision.model;

import com.monedasegura.decision.scoring.ActivationOutcome;
import com.monedasegura.decision.scoring.ScoringModelClient;
import com.monedasegura.decision.web.ConflictException;
import com.monedasegura.decision.web.NotFoundException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The only way to change which model version is {@code ACTIVE}. The scoring-service loads the candidate first,
 * outside any transaction; only then one transaction makes it {@code ACTIVE} and retires the previous one.
 */
@Service
public class ModelActivationService {

	private static final Logger log = LoggerFactory.getLogger(ModelActivationService.class);

	private final ModelVersionRepository models;

	private final ModelRegistry registry;

	private final ScoringModelClient scoringModelClient;

	private final TransactionTemplate transaction;

	public ModelActivationService(ModelVersionRepository models, ModelRegistry registry,
			ScoringModelClient scoringModelClient, PlatformTransactionManager transactionManager) {
		this.models = models;
		this.registry = registry;
		this.scoringModelClient = scoringModelClient;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	public ModelVersionResponse activate(UUID modelVersionId) {
		ModelVersion candidate = find(modelVersionId);
		requireCandidate(candidate);
		ActivationOutcome outcome = scoringModelClient.setActiveModel(candidate.getVersion(),
				candidate.getArtifactUri(), candidate.getArtifactSha256());
		if (outcome instanceof ActivationOutcome.Failed failed) {
			throw new ConflictException(
					"The scoring-service could not load " + candidate.getVersion() + ": " + failed.detail());
		}
		ModelVersionResponse activated = transaction.execute(status -> {
			ModelVersion current = find(modelVersionId);
			requireCandidate(current);
			for (ModelVersion active : models.findByStatus(ModelStatus.ACTIVE)) {
				active.setStatus(ModelStatus.RETIRED);
			}
			current.setStatus(ModelStatus.ACTIVE);
			return registry.describe(current);
		});
		log.info("Model version {} is now ACTIVE", candidate.getVersion());
		return activated;
	}

	private ModelVersion find(UUID modelVersionId) {
		return models.findById(modelVersionId)
			.orElseThrow(() -> new NotFoundException("Model version " + modelVersionId + " does not exist"));
	}

	private static void requireCandidate(ModelVersion model) {
		if (model.getStatus() != ModelStatus.CANDIDATE) {
			throw new ConflictException("Model version " + model.getVersion() + " is " + model.getStatus()
					+ ": only a CANDIDATE can be activated");
		}
	}

}
