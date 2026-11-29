package com.monedasegura.decision.feature;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

final class FeatureSql {

	private FeatureSql() {
	}

	/** The SQL condition that skips {@code excludeTransactionId}; empty when there is none. */
	static String excludeTransaction(FeatureInput input) {
		return input.excludeTransactionId() == null ? "" : "  AND id <> :excludeId\n";
	}

	static OffsetDateTime utc(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}

}
