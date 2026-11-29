package com.monedasegura.decision.decision;

import com.monedasegura.decision.customer.DeviceOs;
import com.monedasegura.decision.transaction.Scenario;
import com.monedasegura.decision.transaction.TransactionSource;
import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A transaction to decide: the contract's {@code TransactionInput} plus where it comes from. {@code occurredAt}
 * may be null (then it is the server time); {@code scenario} is ground truth and never a feature.
 */
public record TransactionCommand(UUID customerId, String deviceFingerprint, DeviceOs deviceOs, TransactionType type,
		String category, BigDecimal amount, String currency, double latitude, double longitude, String counterparty,
		Instant occurredAt, TransactionSource source, Scenario scenario) {

}
