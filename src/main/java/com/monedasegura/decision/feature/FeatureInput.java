package com.monedasegura.decision.feature;

import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A transaction whose features are computed before it is stored. {@code excludeTransactionId}, when
 * set, is a stored transaction that never counts in any feature (for re-evaluating a stored one).
 */
public record FeatureInput(
		UUID customerId,
		UUID deviceId,
		TransactionType type,
		String category,
		BigDecimal amount,
		double latitude,
		double longitude,
		String counterparty,
		Instant occurredAt,
		UUID excludeTransactionId) {

}
