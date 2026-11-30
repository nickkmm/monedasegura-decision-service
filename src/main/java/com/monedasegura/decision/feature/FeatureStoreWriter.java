package com.monedasegura.decision.feature;

import com.monedasegura.decision.customer.SessionEventCommittedEvent;
import com.monedasegura.decision.decision.TransactionCommittedEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Step 4 of the write order (features.md): once Postgres committed a fact, adds it to Redis. Whatever
 * {@code features.recent-source} says, so Redis stays consistent. A failure never reaches the request: Redis then
 * misses a fact, so {@code features:ready} is deleted and the next request triggers a rebuild.
 */
@Component
class FeatureStoreWriter {

	private static final Logger log = LoggerFactory.getLogger(FeatureStoreWriter.class);

	private static final String TTL_SECONDS = Long.toString(FeatureStoreKeys.RETENTION.toSeconds());

	private final FeatureStore store;

	FeatureStoreWriter(FeatureStore store) {
		this.store = store;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onTransaction(TransactionCommittedEvent event) {
		UUID customerId = event.customerId();
		String member = FeatureStoreKeys.transactionMember(event.transactionId(), event.type(), event.amount(),
				event.counterparty());
		try {
			store.execute(redis -> redis.execute(FeatureStoreScripts.APPEND_TRANSACTION,
					List.of(FeatureStoreKeys.transactions(customerId), FeatureStoreKeys.last(customerId)),
					FeatureStoreKeys.score(event.occurredAt()), member, trimScore(event.occurredAt()), TTL_SECONDS,
					Double.toString(event.latitude()), Double.toString(event.longitude()),
					Long.toString(FeatureStoreKeys.epochMicros(event.occurredAt()))));
		}
		catch (RuntimeException ex) {
			failed("transaction", event.transactionId(), ex);
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onSessionEvent(SessionEventCommittedEvent event) {
		try {
			store.execute(redis -> redis.execute(FeatureStoreScripts.APPEND_FACT,
					List.of(FeatureStoreKeys.sessions(event.customerId())), FeatureStoreKeys.score(event.occurredAt()),
					FeatureStoreKeys.sessionMember(event.sessionEventId(), event.eventType().name()),
					trimScore(event.occurredAt()), TTL_SECONDS));
		}
		catch (RuntimeException ex) {
			failed("session event", event.sessionEventId(), ex);
		}
	}

	/** Facts older than 24 h before the written one are dropped. */
	static String trimScore(Instant occurredAt) {
		return FeatureStoreKeys.score(occurredAt.minus(FeatureStoreKeys.RETENTION));
	}

	private void failed(String fact, UUID id, RuntimeException ex) {
		log.warn("Writing {} {} to Redis failed: {}", fact, id, ex.toString());
		store.writeFailed();
	}

}
