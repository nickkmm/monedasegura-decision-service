package com.monedasegura.decision.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.customer.Customer;
import com.monedasegura.decision.customer.CustomerRepository;
import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** With {@code features.recent-source=postgres} (the test default), Redis is never read, whatever it holds. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class RecentSourceSwitchTests {

	@MockitoSpyBean
	private RedisRecentActivitySource redisSource;

	@Autowired
	private RoutingRecentActivitySource router;

	@Autowired
	private PostgresRecentActivitySource postgresSource;

	@Autowired
	private StringRedisTemplate redis;

	@Autowired
	private CustomerRepository customers;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void postgresModeIgnoresWrongRedisKeys() {
		Instant at = Instant.now().truncatedTo(ChronoUnit.MICROS);
		UUID customer = customer();
		jdbc.sql("""
				INSERT INTO transaction (customer_id, type, amount, latitude, longitude, counterparty, source,
				    idempotency_key, occurred_at)
				VALUES (?, 'DEBIT', 20000, 3.45, -76.53, 'shop', 'SEED_DATASET', ?, ?)""")
			.params(customer, UUID.randomUUID().toString(), at.minus(Duration.ofMinutes(2)).atOffset(ZoneOffset.UTC))
			.update();
		redis.opsForValue().set(FeatureStoreKeys.READY, "1");
		for (int i = 0; i < 5; i++) {
			redis.opsForZSet()
				.add(FeatureStoreKeys.transactions(customer), UUID.randomUUID() + ":999999:-",
						FeatureStoreKeys.scoreValue(at.minusSeconds(10 + i)));
		}
		redis.opsForHash().put(FeatureStoreKeys.last(customer), "lat", "48.85");
		redis.opsForHash().put(FeatureStoreKeys.last(customer), "lon", "2.35");
		redis.opsForHash().put(FeatureStoreKeys.last(customer), "at", Long.toString(FeatureStoreKeys.epochMicros(at)));
		FeatureInput input = new FeatureInput(customer, null, TransactionType.DEBIT, "shopping_net",
				new BigDecimal("20000"), 3.45, -76.53, "shop", at, null);
		long readsBefore = scriptCalls();

		RecentActivity activity = router.recentActivity(input);

		assertThat(activity).isEqualTo(postgresSource.recentActivity(input));
		assertThat(activity.txCount5m()).isEqualTo(1);
		assertThat(activity.spend24h()).isEqualTo(20_000.0);
		verify(redisSource, never()).lookup(any());
		verify(redisSource, never()).recentActivity(any());
		assertThat(scriptCalls()).isEqualTo(readsBefore);
	}

	/** How many scripts Redis ran: the read is one script. */
	private long scriptCalls() {
		Properties stats = redis.execute((RedisCallback<Properties>) connection -> connection.serverCommands()
			.info("commandstats"));
		long calls = 0;
		for (String command : new String[] { "cmdstat_get", "cmdstat_evalsha", "cmdstat_eval", "cmdstat_zrangebyscore",
				"cmdstat_zcount", "cmdstat_hgetall", "cmdstat_exists" }) {
			String value = stats.getProperty(command);
			if (value != null) {
				calls += Long.parseLong(value.replaceAll("^calls=(\\d+),.*$", "$1"));
			}
		}
		return calls;
	}

	private UUID customer() {
		Customer customer = new Customer();
		customer.setFullName("Switch Customer");
		customer.setDocumentNumber("1144094821");
		customer.setCountry("CO");
		customer.setHomeCity("Cali");
		customer.setHomeLatitude(3.45);
		customer.setHomeLongitude(-76.53);
		customers.save(customer);
		return customer.getId();
	}

}
