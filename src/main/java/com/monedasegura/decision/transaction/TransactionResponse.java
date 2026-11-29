package com.monedasegura.decision.transaction;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

/**
 * The contract's {@code Transaction}. {@code scenario} is ground truth: return it only to users with
 * {@code DASHBOARD_READ} ({@link #withoutScenario()} drops the key).
 */
public record TransactionResponse(UUID id, UUID customerId, UUID deviceId, TransactionType type,
		@JsonInclude(JsonInclude.Include.NON_NULL) String category, long amount, String currency, double latitude,
		double longitude, @JsonInclude(JsonInclude.Include.NON_NULL) String counterparty, TransactionSource source,
		@JsonInclude(JsonInclude.Include.NON_NULL) Scenario scenario, Instant occurredAt) {

	public static TransactionResponse from(Transaction transaction) {
		return new TransactionResponse(transaction.getId(), transaction.getCustomer().getId(),
				transaction.getDevice() == null ? null : transaction.getDevice().getId(), transaction.getType(),
				transaction.getCategory(), transaction.getAmount().longValueExact(), transaction.getCurrency(),
				transaction.getLatitude(), transaction.getLongitude(), transaction.getCounterparty(),
				transaction.getSource(), transaction.getScenario(), transaction.getOccurredAt());
	}

	public TransactionResponse withoutScenario() {
		return new TransactionResponse(id, customerId, deviceId, type, category, amount, currency, latitude, longitude,
				counterparty, source, null, occurredAt);
	}

}
