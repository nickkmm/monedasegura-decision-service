package com.monedasegura.decision.feature;

import static com.monedasegura.decision.feature.FeatureStoreFixtures.CALI_LAT;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.CALI_LON;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.input;
import static com.monedasegura.decision.feature.FeatureStoreFixtures.transaction;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.transaction.TransactionType;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.autoconfigure.DataRedisConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * With Redis stopped, requests are decided from Postgres within the latency budget and the service stays UP.
 */
@SpringBootTest(properties = "features.recent-source=redis")
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, FeatureStoreFixtures.class,
		RedisOutageTests.OwnRedis.class })
@DirtiesContext
class RedisOutageTests {

	/** Not the shared container: this test stops it. */
	private static final GenericContainer<?> REDIS = new GenericContainer<>(
			DockerImageName.parse("redis:7.4.1-alpine"))
		.withExposedPorts(6379);

	static {
		REDIS.start();
	}

	@Autowired
	private FeatureStoreFixtures fixtures;

	@Autowired
	private PostgresRecentActivitySource postgresSource;

	@Autowired
	private OnlineStoreStatus status;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JsonMapper json;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		FeatureStoreFixtures.scoring(registry);
	}

	@Test
	void withRedisStoppedTransactionsAreDecidedFromPostgresAndTheServiceStaysUp() throws Exception {
		UUID customer = fixtures.customer();
		Instant earlier = FeatureStoreFixtures.micros(Instant.now().minus(Duration.ofMinutes(5)));
		// While Redis is up: also warms up the connection, Hibernate and Jackson.
		fixtures.submit(transaction(customer, TransactionType.DEBIT, 40_000, "Shop A", CALI_LAT, CALI_LON, earlier));
		await().atMost(Duration.ofSeconds(30)).until(() -> status.status() == OnlineStoreStatus.Status.AVAILABLE);

		REDIS.stop();
		long start = System.nanoTime();
		JsonNode response = fixtures
			.submit(transaction(customer, TransactionType.DEBIT, 40_000, "shop a", CALI_LAT, CALI_LON, null));
		long elapsedMillis = Duration.ofNanos(System.nanoTime() - start).toMillis();

		assertThat(elapsedMillis).isLessThan(500);
		Instant occurredAt = Instant.parse(response.at("/transaction/occurredAt").asString());
		UUID transactionId = UUID.fromString(response.at("/transaction/id").asString());
		RecentActivity expected = postgresSource.recentActivity(input(customer, TransactionType.DEBIT, 40_000, "shop a",
				CALI_LAT, CALI_LON, occurredAt, transactionId));
		assertThat(FeatureStoreFixtures.recentActivity(response)).isEqualTo(expected);
		assertThat(expected.sameAmountCounterparty10m()).isEqualTo(1);
		assertThat(status.status()).isEqualTo(OnlineStoreStatus.Status.UNAVAILABLE);

		MockHttpServletResponse health = mvc.perform(get("/api/v1/actuator/health").contextPath("/api/v1"))
			.andReturn()
			.getResponse();
		assertThat(health.getStatus()).isEqualTo(200);
		assertThat(json.readTree(health.getContentAsString()).get("status").asString()).isEqualTo("UP");
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class OwnRedis {

		@Bean
		@Primary
		DataRedisConnectionDetails ownRedisConnectionDetails() {
			String host = REDIS.getHost();
			int port = REDIS.getMappedPort(6379);
			return new DataRedisConnectionDetails() {

				@Override
				public Standalone getStandalone() {
					return Standalone.of(host, port);
				}

			};
		}

	}

}
