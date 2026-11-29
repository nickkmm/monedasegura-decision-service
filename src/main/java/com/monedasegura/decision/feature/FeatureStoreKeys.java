package com.monedasegura.decision.feature;

import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;

/**
 * The Redis keys and members of the online feature store, exactly as features.md "Redis keys" defines them.
 */
final class FeatureStoreKeys {

	static final String READY = "features:ready";

	static final String REBUILDING = "features:rebuilding";

	/** How long a fact is kept, and how long a sorted set lives after its last write. */
	static final Duration RETENTION = Duration.ofHours(24);

	/** The {@code cp} of a member with no counterparty to match. */
	static final String NO_COUNTERPARTY = "-";

	private FeatureStoreKeys() {
	}

	static String transactions(UUID customerId) {
		return "cust:" + customerId + ":tx";
	}

	static String last(UUID customerId) {
		return "cust:" + customerId + ":last";
	}

	static String sessions(UUID customerId) {
		return "cust:" + customerId + ":auth";
	}

	/** Epoch microseconds: the precision Postgres stores. */
	static long epochMicros(Instant instant) {
		return ChronoUnit.MICROS.between(Instant.EPOCH, instant);
	}

	/**
	 * Epoch milliseconds with the microsecond fraction, so a window bound compares to a stored fact as Postgres
	 * does. Returned as the string Redis parses back to the same double.
	 */
	static String score(Instant instant) {
		return Double.toString(scoreValue(instant));
	}

	static double scoreValue(Instant instant) {
		return epochMicros(instant) / 1000.0;
	}

	/** {@code {txId}:{amount}:{cp}}. */
	static String transactionMember(UUID transactionId, TransactionType type, BigDecimal amount,
			String counterparty) {
		if (type == TransactionType.BALANCE_QUERY) {
			return transactionId + ":0:" + NO_COUNTERPARTY;
		}
		return transactionId + ":" + amount(amount) + ":" + counterpartyHash(counterparty);
	}

	/** {@code {eventId}:{eventType}}. */
	static String sessionMember(UUID sessionEventId, String eventType) {
		return sessionEventId + ":" + eventType;
	}

	/** The amount as Postgres stores it ({@code numeric(14, 2)}), with no trailing zeros: whole COP is an integer. */
	static String amount(BigDecimal amount) {
		return amount.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
	}

	/** The first 12 hex characters of the SHA-256 of the normalized counterparty, or {@code -} when it is empty. */
	static String counterpartyHash(String counterparty) {
		String normalized = RecentActivityMath.normalizedCounterparty(counterparty);
		if (normalized.isEmpty()) {
			return NO_COUNTERPARTY;
		}
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest).substring(0, 12);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
