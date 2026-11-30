package com.monedasegura.decision.feature;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Every Redis command of the feature store goes through here: it records the outcome in {@link OnlineStoreStatus}
 * and keeps the marker honest after a failed write.
 */
@Component
class FeatureStore {

	private static final Logger log = LoggerFactory.getLogger(FeatureStore.class);

	private final StringRedisTemplate redis;

	private final OnlineStoreStatus status;

	private final AtomicLong writeFailures = new AtomicLong();

	/** Set while a failed write could not delete {@code features:ready}: the marker is then treated as absent. */
	private volatile boolean markerMustBeDeleted;

	FeatureStore(StringRedisTemplate redis, OnlineStoreStatus status) {
		this.redis = redis;
		this.status = status;
	}

	/** Runs the commands; a pending marker deletion runs first. A Redis error is thrown to the caller. */
	<T> T execute(Function<StringRedisTemplate, T> commands) {
		try {
			if (markerMustBeDeleted) {
				redis.delete(FeatureStoreKeys.READY);
				markerMustBeDeleted = false;
			}
			T result = commands.apply(redis);
			status.succeeded();
			return result;
		}
		catch (RuntimeException ex) {
			status.failed(ex);
			throw ex;
		}
	}

	/** Redis missed a fact: count it and delete {@code features:ready}, now or on the next successful contact. */
	void writeFailed() {
		writeFailures.incrementAndGet();
		markerMustBeDeleted = true;
		try {
			execute(redis -> null);
		}
		catch (RuntimeException ex) {
			log.debug("Deleting {} failed too: it is deleted on the next Redis contact", FeatureStoreKeys.READY);
		}
	}

	boolean markerMustBeDeleted() {
		return markerMustBeDeleted;
	}

	long writeFailures() {
		return writeFailures.get();
	}

}
