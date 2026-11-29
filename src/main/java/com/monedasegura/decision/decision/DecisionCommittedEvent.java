package com.monedasegura.decision.decision;

import java.util.UUID;

/**
 * A decision was stored. Published inside the write transaction: listen with
 * {@code @TransactionalEventListener(phase = AFTER_COMMIT)}.
 */
public record DecisionCommittedEvent(UUID decisionId) {

}
