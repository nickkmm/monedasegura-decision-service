package com.monedasegura.decision.feature;

import static com.monedasegura.decision.feature.FeatureStoreFixtures.BOGOTA_LAT;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.BOGOTA_LON;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.CALI_LAT;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.CALI_LON;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.MEDELLIN_LAT;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.MEDELLIN_LON;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.input;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.transaction;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.feature.RedisRecentActivitySource.Decline;
import com.monedasegura.decision.feature.RedisRecentActivitySource.Lookup;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.transaction.TransactionType;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Redis gives exactly the values Postgres gives for a history written through the real endpoints, or declines.
 */
@SpringBootTest(properties = "features.recent-source=redis")
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, FeatureStoreFixtures.class })
class RedisFeatureParityTests {

	@Autowired
	private FeatureStoreFixtures fixtures;

	@Autowired
	private RedisRecentActivitySource redisSource;

	@Autowired
	private PostgresRecentActivitySource postgresSource;

	@Autowired
	private RoutingRecentActivitySource router;

	@Autowired
	private OnlineStoreStatus status;

	@Autowired
	private StringRedisTemplate redis;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		FeatureStoreFixtures.scoring(registry);
	}

	@BeforeEach
	void storeIsReady() {
		await().atMost(Duration.ofSeconds(30)).until(() -> status.status() == OnlineStoreStatus.Status.AVAILABLE);
		redis.opsForValue().set(FeatureStoreKeys.READY, "1");
	}

	@Test
	void redisMatchesPostgresAtEveryQueryInstant() throws Exception {
		UUID customer = fixtures.customer();
		Instant base = FeatureStoreFixtures.micros(Instant.now().minus(Duration.ofMinutes(50)));
		fixtures.submit(transaction(customer, TransactionType.TRANSFER, 50_000, null, CALI_LAT, CALI_LON, base));
		fixtures.sessionEvent(customer, "LOGIN_FAILED", minutes(base, 1));
		fixtures.submit(transaction(customer, TransactionType.BALANCE_QUERY, 0, "Shop A", CALI_LAT, CALI_LON,
				minutes(base, 3)));
		fixtures.sessionEvent(customer, "LOGIN_FAILED", minutes(base, 4));
		fixtures.sessionEvent(customer, "PASSWORD_CHANGED", minutes(base, 6));
		fixtures.submit(transaction(customer, TransactionType.DEBIT, 20_000, "Shop A", CALI_LAT, CALI_LON,
				minutes(base, 12)));
		// The duplicate charge: same amount, same counterparty once normalized.
		fixtures.submit(transaction(customer, TransactionType.DEBIT, 20_000, " shop a ", CALI_LAT, CALI_LON,
				minutes(base, 14)));
		Instant newest = minutes(base, 20);
		fixtures.submit(transaction(customer, TransactionType.DEBIT, 70_000, "Far Store", MEDELLIN_LAT, MEDELLIN_LON,
				newest));
		// Back-dated: written after the newest transaction and session event.
		fixtures.submit(transaction(customer, TransactionType.DEBIT, 20_000, "SHOP A", BOGOTA_LAT, BOGOTA_LON,
				minutes(base, 16)));
		fixtures.sessionEvent(customer, "LOGIN_FAILED", minutes(base, 8));
		fixtures.submit(transaction(customer, TransactionType.CREDIT, 1_000, "", CALI_LAT, CALI_LON,
				minutes(base, 9)));

		Instant afterNewest = newest.plusMillis(1);
		List<FeatureInput> queries = List.of(
				// The back-dated Bogota transaction is not the previous one: Medellin (20 m) is.
				input(customer, TransactionType.DEBIT, 20_000, "shop a", CALI_LAT, CALI_LON, afterNewest, null),
				input(customer, TransactionType.BALANCE_QUERY, 20_000, "shop a", CALI_LAT, CALI_LON, afterNewest, null),
				input(customer, TransactionType.DEBIT, 20_000, "  ", CALI_LAT, CALI_LON, afterNewest, null),
				// The 5 m window starts exactly at the newest transaction, then 1 µs after it.
				input(customer, TransactionType.DEBIT, 70_000, "far store", MEDELLIN_LAT, MEDELLIN_LON,
						minutes(newest, 5), null),
				input(customer, TransactionType.DEBIT, 70_000, "far store", MEDELLIN_LAT, MEDELLIN_LON,
						minutes(newest, 5).plusNanos(1_000), null),
				// The 1 h window starts exactly at the first transaction, then 1 µs after it.
				input(customer, TransactionType.TRANSFER, 50_000, null, CALI_LAT, CALI_LON, minutes(base, 60), null),
				input(customer, TransactionType.TRANSFER, 50_000, null, CALI_LAT, CALI_LON,
						minutes(base, 60).plusNanos(1_000), null),
				input(customer, TransactionType.DEBIT, 20_000, "Shop A", BOGOTA_LAT, BOGOTA_LON, minutes(base, 61),
						null));

		for (FeatureInput query : queries) {
			Lookup lookup = redisSource.lookup(query);
			assertThat(lookup).as("%s", query).isInstanceOf(Lookup.Served.class);
			RecentActivity expected = postgresSource.recentActivity(query);
			assertThat(((Lookup.Served) lookup).activity()).as("%s", query).isEqualTo(expected);
			assertThat(router.recentActivity(query)).isEqualTo(expected);
		}

		RecentActivity afterHistory = postgresSource.recentActivity(queries.get(0));
		assertThat(afterHistory.sameAmountCounterparty10m()).isEqualTo(3);
		assertThat(afterHistory.minutesSincePrev()).isEqualTo(1.0 / 60_000);
		assertThat(afterHistory.kmFromPrev())
			.isEqualTo(Haversine.km(MEDELLIN_LAT, MEDELLIN_LON, CALI_LAT, CALI_LON));
		assertThat(afterHistory.failedLogins1h()).isEqualTo(3);
		assertThat(afterHistory.passwordChanged24h()).isTrue();
		assertThat(postgresSource.recentActivity(queries.get(3)).txCount5m()).isEqualTo(1);
		assertThat(postgresSource.recentActivity(queries.get(4)).txCount5m()).isZero();
		assertThat(postgresSource.recentActivity(queries.get(5)).txCount1h())
			.isEqualTo(postgresSource.recentActivity(queries.get(6)).txCount1h() + 1);
	}

	@Test
	void aQueryBeforeTheNewestFactIsDeclinedAndServedByPostgres() throws Exception {
		UUID customer = fixtures.customer();
		Instant base = FeatureStoreFixtures.micros(Instant.now().minus(Duration.ofMinutes(30)));
		fixtures.submit(transaction(customer, TransactionType.DEBIT, 20_000, "Shop A", CALI_LAT, CALI_LON, base));
		fixtures.submit(transaction(customer, TransactionType.DEBIT, 30_000, "Shop B", BOGOTA_LAT, BOGOTA_LON,
				minutes(base, 10)));
		FeatureInput beforeNewest = input(customer, TransactionType.DEBIT, 20_000, "Shop A", CALI_LAT, CALI_LON,
				minutes(base, 5), null);

		assertThat(redisSource.lookup(beforeNewest)).isEqualTo(new Lookup.Declined(Decline.OUT_OF_ORDER));
		assertThat(router.recentActivity(beforeNewest)).isEqualTo(postgresSource.recentActivity(beforeNewest));
		assertThat(redis.hasKey(FeatureStoreKeys.READY)).isTrue();
	}

	private static Instant minutes(Instant from, long minutes) {
		return from.plus(Duration.ofMinutes(minutes));
	}

}
