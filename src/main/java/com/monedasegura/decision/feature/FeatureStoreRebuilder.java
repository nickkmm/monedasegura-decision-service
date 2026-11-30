package com.monedasegura.decision.feature;

import com.monedasegura.decision.feature.FeatureStoreProperties.RecentSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Starts the rebuild of the Redis feature store (features.md, "Rebuild when Redis is empty") off the calling
 * thread, at most one at a time per instance.
 */
@Component
public class FeatureStoreRebuilder {

	private static final Logger log = LoggerFactory.getLogger(FeatureStoreRebuilder.class);

	private final FeatureStoreProperties properties;

	private final FeatureStore store;

	private final FeatureStoreLoader loader;

	private final OnlineStoreStatus status;

	FeatureStoreRebuilder(FeatureStoreProperties properties, FeatureStore store, FeatureStoreLoader loader,
			OnlineStoreStatus status) {
		this.properties = properties;
		this.store = store;
		this.loader = loader;
		this.status = status;
	}

	/** Returns at once; the rebuild runs on the task executor unless this instance already runs one. */
	public void trigger() {
		if (!status.startRebuild()) {
			return;
		}
		try {
			loader.rebuildAsync();
		}
		catch (RuntimeException ex) {
			status.rebuildFinished();
			log.warn("The feature store rebuild could not start: {}", ex.toString());
		}
	}

	/** With Redis reads on, rebuilds an empty store at startup; a Redis error is only logged. */
	@Async
	@EventListener(ApplicationReadyEvent.class)
	public void rebuildIfEmpty() {
		if (properties.recentSource() != RecentSource.REDIS) {
			return;
		}
		try {
			if (store.execute(redis -> redis.hasKey(FeatureStoreKeys.READY))) {
				return;
			}
			log.info("{} is absent: rebuilding the feature store", FeatureStoreKeys.READY);
			trigger();
		}
		catch (RuntimeException ex) {
			log.warn("Checking the feature store at startup failed: {}", ex.toString());
		}
	}

}
