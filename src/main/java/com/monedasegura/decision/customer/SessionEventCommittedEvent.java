package com.monedasegura.decision.customer;

import java.time.Instant;
import java.util.UUID;

/**
 * A session event was stored. Published inside the write transaction: listen with
 * {@code @TransactionalEventListener(phase = AFTER_COMMIT)}.
 */
public record SessionEventCommittedEvent(UUID sessionEventId, UUID customerId, SessionEventType eventType,
		Instant occurredAt) {

}
