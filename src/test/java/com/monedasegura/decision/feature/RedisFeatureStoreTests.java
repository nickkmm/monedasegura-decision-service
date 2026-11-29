package com.monedasegura.decision.feature;

import static com.monedasegura.decision.feature.FeatureStoreFixtures.CALI_LAT;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.CALI_LON;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.input;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.transaction;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.transaction.TransactionType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "features.recent-source=redis")
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, FeatureStoreFixtures.class })
class RedisFeatureStoreTests {

	@Autowired
	private FeatureStoreFixtures fixtures;

	@Autowired
	private PostgresRecentActivitySource postgresSource;

	@Autowired
	private FeatureStoreRebuilder rebuilder;

	@Autowired
	private FeatureStoreLoader loader;

	@Autowired
	private OnlineStoreStatus status;

	@Autowired
	private StringRedisTemplate redis;

	@Autowired
	private JsonMapper json;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		FeatureStoreFixtures.scoring(registry);
	}

	@BeforeEach
	void noRebuildRuns() {
		awaitNoRebuild();
	}

	@Test
	void aPostedTransactionIsWrittenToRedisAndAReplayWritesNothing() throws Exception {
		UUID customer = fixtures.customer();
		Map<String, Object> body = transaction(customer, TransactionType.DEBIT, 125_000, "  ACC-Shop-77 ", CALI_LAT,
				CALI_LON, null);
		String key = UUID.randomUUID().toString();

		JsonNode response = json.readTree(fixtures.submit(key, body).getContentAsString());

		String transactionId = response.at("/transaction/id").asString();
		String hash = HexFormat.of()
			.formatHex(MessageDigest.getInstance("SHA-256").digest("acc-shop-77".getBytes(StandardCharsets.UTF_8)))
			.substring(0, 12);
		String txKey = FeatureStoreKeys.transactions(customer);
		assertThat(redis.opsForZSet().range(txKey, 0, -1)).contains(transactionId + ":125000:" + hash);
		assertThat(redis.getExpire(txKey)).isPositive().isLessThanOrEqualTo(86_400);
		Map<Object, Object> last = redis.opsForHash().entries(FeatureStoreKeys.last(customer));
		assertThat(last).containsEntry("lat", Double.toString(CALI_LAT)).containsEntry("lon", Double.toString(CALI_LON));
		Long size = redis.opsForZSet().zCard(txKey);

		assertThat(fixtures.submit(key, body).getStatus()).isEqualTo(200);

		assertThat(redis.opsForZSet().zCard(txKey)).isEqualTo(size);
	}

	@Test
	void afterFlushallTheRequestUsesPostgresAndARebuildRestoresTheKeys() throws Exception {
		UUID customer = fixtures.customer();
		Instant earlier = FeatureStoreFixtures.micros(Instant.now().minus(Duration.ofMinutes(20)));
		JsonNode first = fixtures
			.submit(transaction(customer, TransactionType.DEBIT, 40_000, "Shop A", CALI_LAT, CALI_LON, earlier));
		fixtures.sessionEvent(customer, "LOGIN_FAILED", earlier.plusSeconds(60));
		redis.execute((RedisCallback<Void>) connection -> {
			connection.serverCommands().flushAll();
			return null;
		});

		JsonNode response = fixtures
			.submit(transaction(customer, TransactionType.DEBIT, 40_000, "shop a", CALI_LAT, CALI_LON, null));

		Instant occurredAt = Instant.parse(response.at("/transaction/occurredAt").asString());
		UUID transactionId = UUID.fromString(response.at("/transaction/id").asString());
		RecentActivity expected = postgresSource.recentActivity(input(customer, TransactionType.DEBIT, 40_000, "shop a",
				CALI_LAT, CALI_LON, occurredAt, transactionId));
		assertThat(FeatureStoreFixtures.recentActivity(response)).isEqualTo(expected);
		assertThat(expected.txCount1h()).isEqualTo(1);
		assertThat(expected.failedLogins1h()).isEqualTo(1);

		await().atMost(Duration.ofSeconds(30))
			.untilAsserted(() -> assertThat(redis.opsForValue().get(FeatureStoreKeys.READY)).isEqualTo("1"));
		assertThat(redis.opsForZSet().range(FeatureStoreKeys.transactions(customer), 0, -1))
			.anyMatch(member -> member.startsWith(first.at("/transaction/id").asString() + ":"))
			.anyMatch(member -> member.startsWith(transactionId + ":"));
		assertThat(redis.opsForZSet().zCard(FeatureStoreKeys.sessions(customer))).isEqualTo(1);
		assertThat(redis.opsForHash().get(FeatureStoreKeys.last(customer), "at"))
			.isEqualTo(Long.toString(FeatureStoreKeys.epochMicros(occurredAt)));
		assertThat(redis.hasKey(FeatureStoreKeys.REBUILDING)).isFalse();
	}

	@Test
	void twoTriggersAtOnceRunOneRebuild() throws Exception {
		redis.delete(FeatureStoreKeys.READY);
		int before = loader.rebuilds();
		CountDownLatch start = new CountDownLatch(1);
		CompletableFuture<Void> one = CompletableFuture.runAsync(() -> trigger(start));
		CompletableFuture<Void> two = CompletableFuture.runAsync(() -> trigger(start));

		start.countDown();
		CompletableFuture.allOf(one, two).join();
		awaitNoRebuild();

		assertThat(loader.rebuilds()).isEqualTo(before + 1);
		assertThat(redis.opsForValue().get(FeatureStoreKeys.READY)).isEqualTo("1");
		assertThat(redis.hasKey(FeatureStoreKeys.REBUILDING)).isFalse();
	}

	@Test
	void anotherInstancesRebuildGuardSkipsTheRebuild() {
		redis.delete(FeatureStoreKeys.READY);
		redis.opsForValue().set(FeatureStoreKeys.REBUILDING, "1", Duration.ofSeconds(60));
		int before = loader.rebuilds();

		rebuilder.trigger();
		awaitNoRebuild();

		assertThat(loader.rebuilds()).isEqualTo(before);
		assertThat(redis.hasKey(FeatureStoreKeys.READY)).isFalse();
		redis.delete(FeatureStoreKeys.REBUILDING);
	}

	@Test
	void aFailedWriteDeletesTheMarker() {
		redis.opsForValue().set(FeatureStoreKeys.READY, "1");
		FeatureStore store = new FeatureStore(redis, new OnlineStoreStatus());

		store.writeFailed();

		assertThat(store.writeFailures()).isEqualTo(1);
		assertThat(store.markerMustBeDeleted()).isFalse();
		assertThat(redis.hasKey(FeatureStoreKeys.READY)).isFalse();
	}

	private void trigger(CountDownLatch start) {
		try {
			start.await();
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		rebuilder.trigger();
	}

	private void awaitNoRebuild() {
		await().atMost(Duration.ofSeconds(30)).until(() -> !status.isRebuilding());
	}

}
