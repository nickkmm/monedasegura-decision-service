package com.monedasegura.decision.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Runs {@link RetrainingService#run} daily at 02:00 Colombia time, only when {@code retraining.schedule-enabled=true}.
 * A failed or concurrent run is only logged. Tests leave it off and call {@code run} directly.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("retraining.schedule-enabled")
public class RetrainingScheduling {

	private static final Logger log = LoggerFactory.getLogger(RetrainingScheduling.class);

	private final RetrainingService retraining;

	public RetrainingScheduling(RetrainingService retraining) {
		this.retraining = retraining;
	}

	@Scheduled(cron = "0 0 2 * * *", zone = "America/Bogota")
	void retrain() {
		try {
			retraining.run(ModelTrigger.SCHEDULED, null);
		}
		catch (RuntimeException ex) {
			log.warn("The scheduled retraining failed", ex);
		}
	}

}
