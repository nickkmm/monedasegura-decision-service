package com.monedasegura.decision.model;

import com.monedasegura.decision.transaction.TransactionRepository;
import com.monedasegura.decision.transaction.TransactionSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * On a fresh stack (no model version yet, but a loaded seed dataset), trains the first model once at startup, off
 * the startup thread. Only when {@code retraining.bootstrap-enabled=true}; a failure is only logged.
 */
@Component
@ConditionalOnBooleanProperty("retraining.bootstrap-enabled")
public class RetrainingBootstrap {

	private static final Logger log = LoggerFactory.getLogger(RetrainingBootstrap.class);

	private final RetrainingService retraining;

	private final ModelVersionRepository models;

	private final TransactionRepository transactions;

	public RetrainingBootstrap(RetrainingService retraining, ModelVersionRepository models,
			TransactionRepository transactions) {
		this.retraining = retraining;
		this.models = models;
		this.transactions = transactions;
	}

	@Async
	@EventListener(ApplicationReadyEvent.class)
	public void bootstrap() {
		try {
			if (models.count() > 0 || !transactions.existsBySource(TransactionSource.SEED_DATASET)) {
				return;
			}
			log.info("No model version yet: training the first one from the seed dataset");
			retraining.run(ModelTrigger.SCHEDULED, null);
		}
		catch (RuntimeException ex) {
			log.warn("The bootstrap retraining failed", ex);
		}
	}

}
