package com.monedasegura.decision.decision;

import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A transaction was stored, decided or not ({@code BALANCE_QUERY}). Published inside the write transaction:
 * listen with {@code @TransactionalEventListener(phase = AFTER_COMMIT)}.
 */
public record TransactionCommittedEvent(UUID transactionId, UUID customerId, TransactionType type, BigDecimal amount,
		String counterparty, double latitude, double longitude, Instant occurredAt) {

}
