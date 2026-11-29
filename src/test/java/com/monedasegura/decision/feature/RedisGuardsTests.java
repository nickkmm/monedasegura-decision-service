package com.monedasegura.decision.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.feature.RedisRecentActivitySource.Decline;
import com.monedasegura.decision.feature.RedisRecentActivitySource.Lookup;
import com.monedasegura.decision.feature.RedisRecentActivitySource.Scored;
import com.monedasegura.decision.feature.RedisRecentActivitySource.Snapshot;
import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Guards (a) to (d): when Redis cannot give the exact Postgres answer, it declines. */
class RedisGuardsTests {

	private static final Instant AT = Instant.now().truncatedTo(ChronoUnit.MICROS);

	private static final FeatureInput INPUT = new FeatureInput(UUID.randomUUID(), null, TransactionType.DEBIT,
			"shopping_net", new BigDecimal("1000"), 3.45, -76.53, "shop", AT, null);

	@Test
	void aSnapshotInOrderIsServed() {
		assertThat(RedisRecentActivitySource.decline(INPUT, snapshot("1", 0, 0, lastAt(AT.minusSeconds(60)), true),
				false))
			.isNull();
		assertThat(RedisRecentActivitySource.decline(INPUT, snapshot("1", 0, 0, Map.of(), false), false)).isNull();
	}

	@Test
	void aAnAbsentMarkerOrAPendingDeletionIsDeclined() {
		assertThat(RedisRecentActivitySource.decline(INPUT, snapshot("", 0, 0, Map.of(), true), false))
			.isEqualTo(Decline.MARKER_ABSENT);
		assertThat(RedisRecentActivitySource.decline(INPUT, snapshot("1", 0, 0, Map.of(), true), true))
			.isEqualTo(Decline.MARKER_ABSENT);
	}

	@Test
	void bAFactAtOrAfterTheRequestIsDeclined() {
		assertThat(RedisRecentActivitySource.decline(INPUT, snapshot("1", 1, 0, Map.of(), true), false))
			.isEqualTo(Decline.OUT_OF_ORDER);
		assertThat(RedisRecentActivitySource.decline(INPUT, snapshot("1", 0, 1, Map.of(), true), false))
			.isEqualTo(Decline.OUT_OF_ORDER);
		assertThat(RedisRecentActivitySource.decline(INPUT, snapshot("1", 0, 0, lastAt(AT), true), false))
			.isEqualTo(Decline.OUT_OF_ORDER);
	}

	@Test
	void cAStaleRequestIsDeclinedWithoutRedis() {
		FeatureInput stale = new FeatureInput(INPUT.customerId(), null, TransactionType.DEBIT, "shopping_net",
				new BigDecimal("1000"), 3.45, -76.53, "shop", AT.minus(Duration.ofMinutes(61)), null);

		// No store: a stale request never reaches Redis.
		assertThat(new RedisRecentActivitySource(null).lookup(stale)).isEqualTo(new Lookup.Declined(Decline.STALE));
	}

	@Test
	void dAnExpiredTxKeyWithARecentLastTransactionIsDeclined() {
		assertThat(RedisRecentActivitySource.decline(INPUT,
				snapshot("1", 0, 0, lastAt(AT.minus(Duration.ofHours(23))), false), false))
			.isEqualTo(Decline.EXPIRED);
		assertThat(RedisRecentActivitySource.decline(INPUT,
				snapshot("1", 0, 0, lastAt(AT.minus(Duration.ofHours(25))), false), false))
			.isNull();
	}

	private static Map<String, String> lastAt(Instant at) {
		return Map.of("lat", "3.45", "lon", "-76.53", "at", Long.toString(FeatureStoreKeys.epochMicros(at)));
	}

	private static Snapshot snapshot(String ready, long transactionsLater, long sessionsLater, Map<String, String> last,
			boolean transactionsKeyExists) {
		List<Scored> none = List.of();
		return new Snapshot(ready, none, transactionsLater, last, none, sessionsLater, transactionsKeyExists);
	}

}
