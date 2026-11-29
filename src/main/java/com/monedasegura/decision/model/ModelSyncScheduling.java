package com.monedasegura.decision.model;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Runs {@link ModelSync#sync()} at startup and then every 30 s, only when {@code scoring.model-sync.enabled=true}.
 * Tests leave it off and call {@code sync()} directly.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("scoring.model-sync.enabled")
public class ModelSyncScheduling {

	private final ModelSync modelSync;

	public ModelSyncScheduling(ModelSync modelSync) {
		this.modelSync = modelSync;
	}

	@Scheduled(fixedDelay = 30, initialDelay = 0, timeUnit = TimeUnit.SECONDS)
	void sync() {
		modelSync.sync();
	}

}
