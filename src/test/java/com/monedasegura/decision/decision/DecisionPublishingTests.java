package com.monedasegura.decision.decision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.scoring.ScoringStub;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.NestedTestConfiguration.EnclosingConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Every committed decision reaches the {@code decisions} topic, and a dead broker never slows the request. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class DecisionPublishingTests {

	private static final ScoringStub SCORING = new ScoringStub().start();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private KafkaContainer kafka;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", SCORING::baseUrl);
		registry.add("scoring.score-timeout", () -> "5s");
		registry.add("scoring.connect-timeout", () -> "1s");
	}

	@AfterAll
	static void stopScoring() {
		SCORING.stop();
	}

	@BeforeEach
	void lowScore() {
		SCORING.answer("POST", "/score", 200, "{\"score\":0.1,\"modelVersion\":\"v1\",\"latencyMs\":3}");
	}

	@Test
	void aDecisionIsPublishedOnceKeyedByItsTransaction() throws Exception {
		JsonNode decision = submit(mvc, json, auth.createUser(RoleCode.ADMIN).authorization(), customer(jdbc));
		String transactionId = decision.get("transactionId").asString();

		List<ConsumerRecord<String, String>> records = DecisionTopic.records(kafka.getBootstrapServers(),
				transactionId, 1);

		assertThat(records).hasSize(1);
		assertThat(records.get(0).key()).isEqualTo(transactionId);
		JsonNode event = json.readTree(records.get(0).value());
		assertThat(event.get("decisionId").asString()).isEqualTo(decision.get("id").asString());
		assertThat(event.get("transactionId").asString()).isEqualTo(transactionId);
		assertThat(event.get("kind").asString()).isEqualTo("ORIGINAL");
		assertThat(event.get("verdict").asString()).isEqualTo(decision.get("verdict").asString());
		assertThat(event.get("degraded").asBoolean()).isFalse();
		assertThat(event.get("score").asDouble()).isEqualTo(0.1);
	}

	/** Its own context: every Kafka client of the application points at a port nothing listens on. */
	@Nested
	@NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
	@SpringBootTest(properties = "spring.kafka.admin.auto-create=false")
	@AutoConfigureMockMvc
	@Import({ TestcontainersConfiguration.class, TestAuth.class, WithADeadBroker.DeadBroker.class })
	class WithADeadBroker {

		@Autowired
		private MockMvc mvc;

		@Autowired
		private TestAuth auth;

		@Autowired
		private JsonMapper json;

		@Autowired
		private JdbcClient jdbc;

		@DynamicPropertySource
		static void scoring(DynamicPropertyRegistry registry) {
			DecisionPublishingTests.scoring(registry);
		}

		@Test
		void aTransactionIsStillDecidedWithinTheBudget() throws Exception {
			String authorization = auth.createUser(RoleCode.ADMIN).authorization();
			UUID customerId = customer(jdbc);
			// The first request of a JVM loads Hibernate, Jackson and the HTTP client: keep it out of the timing.
			submit(mvc, json, authorization, customerId);

			long start = System.nanoTime();
			JsonNode decision = submit(mvc, json, authorization, customerId);
			long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

			assertThat(decision.get("verdict").asString()).isEqualTo("APPROVE");
			assertThat(elapsedMillis).isLessThan(500);
		}

		// A nested class of the test class only, so the enclosing class's context keeps the real broker.
		@TestConfiguration(proxyBeanMethods = false)
		static class DeadBroker {

			@Bean
			@Primary
			KafkaConnectionDetails deadBrokerConnectionDetails() {
				List<String> servers = List.of("127.0.0.1:" + closedPort());
				return () -> servers;
			}

			private static int closedPort() {
				try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
					return socket.getLocalPort();
				}
				catch (IOException ex) {
					throw new UncheckedIOException(ex);
				}
			}

		}

	}

	static UUID customer(JdbcClient jdbc) {
		return jdbc.sql("""
				INSERT INTO customer (full_name, document_number, home_city, home_latitude, home_longitude, created_at)
				VALUES ('Kafka Test', '000', 'Cali', 3.4516, -76.5320, now() - interval '1 year') RETURNING id
				""").query(UUID.class).single();
	}

	/** Submits a transaction that matches no seed rule and returns the decision of the 201 response. */
	static JsonNode submit(MockMvc mvc, JsonMapper json, String authorization, UUID customerId) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", customerId.toString());
		body.put("deviceFingerprint", "fp-" + UUID.randomUUID());
		body.put("type", "DEBIT");
		body.put("category", "grocery_pos");
		body.put("amount", 10_000);
		body.put("latitude", 3.4516);
		body.put("longitude", -76.5320);
		MockHttpServletResponse response = mvc
			.perform(post("/api/v1/transactions").contextPath("/api/v1")
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.header(HttpHeaders.AUTHORIZATION, authorization)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body)))
			.andReturn()
			.getResponse();
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
		return json.readTree(response.getContentAsString()).get("decision");
	}

}
