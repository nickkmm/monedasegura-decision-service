package com.monedasegura.decision.simulator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, SimulatorTests.SeededRandom.class })
class SimulatorTests {

	private static final StubScoringService STUB = StubScoringService.start();

	// Every history customer spends 100,000 COP on average over the last 30 days.
	private static final double AVERAGE = 100_000;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcClient jdbc;

	private String admin;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", STUB::baseUrl);
		registry.add("scoring.score-timeout", () -> "5s");
		registry.add("scoring.connect-timeout", () -> "1s");
		// The breaker never opens here, so the 503s of one test do not degrade the next ones.
		registry.add("scoring.breaker.sliding-window-size", () -> "1000");
		registry.add("scoring.breaker.minimum-number-of-calls", () -> "1000");
	}

	@BeforeEach
	void setUp() {
		jdbc.sql("""
				INSERT INTO model_version (version, trigger, algorithm, metrics_json, artifact_uri, artifact_sha256,
				    status, trained_at)
				VALUES ('v1', 'MANUAL', 'xgboost', '{}', 'test://models/v1', repeat('a', 64), 'ACTIVE', now())
				ON CONFLICT (artifact_uri) DO NOTHING""").update();
		admin = auth.createUser(RoleCode.ADMIN).authorization();
		STUB.answer(0.1);
		STUB.clear();
	}

	@Test
	void normalRunDecidesApprovedDebitsFromTheCustomersHabits() throws Exception {
		UUID customerId = customerWithHistory("Cali", 3.4516, -76.5320);
		Instant before = Instant.now();

		MockHttpServletResponse response = run(Map.of("scenario", "NORMAL", "customerId", customerId, "count", 3),
				admin);

		Instant after = Instant.now();
		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.get("scenario").asString()).isEqualTo("NORMAL");
		assertThat(body.at("/customer/id").asString()).isEqualTo(customerId.toString());
		assertThat(body.get("sessionEvents").size()).isZero();
		JsonNode results = body.get("results");
		assertThat(results.size()).isEqualTo(3);
		List<Instant> occurredAt = new ArrayList<>();
		for (JsonNode result : results) {
			JsonNode transaction = result.get("transaction");
			assertThat(transaction.get("source").asString()).isEqualTo("SIMULATOR");
			assertThat(transaction.get("scenario").asString()).isEqualTo("NORMAL");
			assertThat(transaction.get("type").asString()).isEqualTo("DEBIT");
			assertThat(transaction.get("amount").asLong() % 100).isZero();
			assertThat(transaction.get("amount").asDouble()).isBetween(0.5 * AVERAGE - 50, 1.5 * AVERAGE + 50);
			assertThat(result.at("/decision/verdict").asString()).isEqualTo("APPROVE");
			assertThat(result.at("/decision/features/is_new_device").asBoolean()).isFalse();
			occurredAt.add(Instant.parse(transaction.get("occurredAt").asString()));
		}
		assertThat(Duration.between(occurredAt.get(0), occurredAt.get(1))).isEqualTo(Duration.ofMinutes(15));
		assertThat(Duration.between(occurredAt.get(1), occurredAt.get(2))).isEqualTo(Duration.ofMinutes(15));
		assertThat(occurredAt.get(2)).isBetween(before.minusMillis(1), after);
	}

	@Test
	void cardFraudIsANightBurstOfLargeOnlineCharges() throws Exception {
		UUID customerId = customerWithHistory("Medellín", 6.2442, -75.5812);

		MockHttpServletResponse response = run(
				Map.of("scenario", "CARD_FRAUD", "customerId", customerId, "count", 3), admin);

		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode results = json.readTree(response.getContentAsString()).get("results");
		assertThat(results.size()).isEqualTo(3);
		assertThat(jdbc.sql("""
				SELECT count(*) FROM transaction
				WHERE customer_id = ? AND scenario = 'CARD_FRAUD' AND source = 'SIMULATOR'""")
			.param(customerId)
			.query(Long.class)
			.single()).isEqualTo(3);
		Instant previous = null;
		for (JsonNode result : results) {
			assertThat(result.at("/transaction/type").asString()).isEqualTo("DEBIT");
			assertThat(result.at("/transaction/category").asString()).isIn("shopping_net", "misc_net");
			assertThat(result.at("/decision/features/is_night").asBoolean()).isTrue();
			assertThat(result.at("/transaction/amount").asDouble()).isGreaterThanOrEqualTo(5 * AVERAGE);
			Instant occurredAt = Instant.parse(result.at("/transaction/occurredAt").asString());
			assertThat(occurredAt).isBeforeOrEqualTo(Instant.now());
			if (previous != null) {
				assertThat(Duration.between(previous, occurredAt)).isBetween(Duration.ofMinutes(1),
						Duration.ofMinutes(3));
			}
			previous = occurredAt;
		}
		JsonNode first = results.get(0);
		JsonNode second = results.get(1);
		assertThat(first.at("/decision/features/amount_vs_avg_30d").asDouble()).isGreaterThanOrEqualTo(5);
		assertThat(second.at("/transaction/amount")).isEqualTo(first.at("/transaction/amount"));
		assertThat(second.at("/transaction/counterparty")).isEqualTo(first.at("/transaction/counterparty"));
		assertThat(second.at("/decision/features/same_amount_counterparty_10m").asInt()).isGreaterThanOrEqualTo(1);
	}

	@Test
	void atoTransfersAreBlockedWhenScoringAnswers() throws Exception {
		assertAtoIsBlocked(false);
	}

	@Test
	void atoTransfersAreBlockedWithRulesOnlyWhenScoringIsUnavailable() throws Exception {
		STUB.unavailable();
		assertAtoIsBlocked(true);
	}

	@Test
	void originationCreatesANewCustomerWithSessionEventsAndLargeTransfers() throws Exception {
		Instant before = Instant.now();

		MockHttpServletResponse response = run(Map.of("scenario", "ORIGINATION"), admin);

		Instant after = Instant.now();
		assertThat(response.getStatus()).isEqualTo(201);
		String raw = response.getContentAsString();
		JsonNode body = json.readTree(raw);
		assertThat(body.get("scenario").asString()).isEqualTo("ORIGINATION");
		JsonNode customer = body.get("customer");
		assertThat(customer.propertyNames()).containsExactlyInAnyOrder("id", "maskedName", "maskedDocument",
				"homeCity", "createdAt");
		assertThat(customer.get("maskedName").asString()).matches("\\S+( \\S\\*\\*\\*)+");
		assertThat(customer.get("maskedDocument").asString()).matches("\\*{4}\\d{4}");
		UUID customerId = UUID.fromString(customer.get("id").asString());
		Map<String, Object> row = jdbc.sql("SELECT full_name, document_number, created_at FROM customer WHERE id = ?")
			.param(customerId)
			.query()
			.singleRow();
		Instant createdAt = ((Timestamp) row.get("created_at")).toInstant();
		assertThat(createdAt).isBetween(before.minus(Duration.ofMinutes(15)).minusMillis(1),
				after.minus(Duration.ofMinutes(15)));
		assertThat(raw).doesNotContain((String) row.get("full_name"), (String) row.get("document_number"));

		JsonNode sessionEvents = body.get("sessionEvents");
		assertThat(sessionEvents.size()).isEqualTo(2);
		assertThat(sessionEvents.get(0).get("eventType").asString()).isEqualTo("DEVICE_REGISTERED");
		assertThat(sessionEvents.get(1).get("eventType").asString()).isEqualTo("LOGIN_OK");
		JsonNode results = body.get("results");
		assertThat(results.size()).isEqualTo(3);
		for (JsonNode result : results) {
			assertThat(result.at("/transaction/type").asString()).isEqualTo("TRANSFER");
			assertThat(result.at("/transaction/customerId").asString()).isEqualTo(customerId.toString());
			assertThat(result.at("/transaction/scenario").asString()).isEqualTo("ORIGINATION");
			assertThat(result.at("/transaction/amount").asLong()).isBetween(3_000_000L, 9_000_000L);
			assertThat(result.at("/decision/features/account_age_days").asDouble()).isLessThan(1);
		}
	}

	@Test
	void normalWithoutCustomerIdIs400NamingIt() throws Exception {
		MockHttpServletResponse response = run(Map.of("scenario", "NORMAL"), admin);

		assertThat(response.getStatus()).isEqualTo(400);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(json.readTree(response.getContentAsString()).at("/errors/0/field").asString())
			.isEqualTo("customerId");
	}

	@Test
	void unknownCustomerIs404AndGeneratesNothing() throws Exception {
		UUID customerId = UUID.randomUUID();

		MockHttpServletResponse response = run(Map.of("scenario", "NORMAL", "customerId", customerId), admin);

		assertThat(response.getStatus()).isEqualTo(404);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(jdbc.sql("SELECT count(*) FROM transaction WHERE customer_id = ?")
			.param(customerId)
			.query(Long.class)
			.single()).isZero();
		assertThat(STUB.requests()).isEmpty();
	}

	@Test
	void outOfRangeCountOrUnknownScenarioIs400() throws Exception {
		UUID customerId = customerWithHistory("Cartagena", 10.3910, -75.4794);

		for (int count : new int[] { 0, 51 }) {
			MockHttpServletResponse response = run(
					Map.of("scenario", "NORMAL", "customerId", customerId, "count", count), admin);
			assertThat(response.getStatus()).isEqualTo(400);
			assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		}
		assertThat(run(Map.of("scenario", "DATASET_FRAUD", "customerId", customerId), admin).getStatus())
			.isEqualTo(400);
		assertThat(run(Map.of("customerId", customerId), admin).getStatus()).isEqualTo(400);
		assertThat(jdbc.sql("SELECT count(*) FROM transaction WHERE customer_id = ? AND source = 'SIMULATOR'")
			.param(customerId)
			.query(Long.class)
			.single()).isZero();
	}

	@Test
	void anAnalystCannotRunTheSimulatorOrListCustomers() throws Exception {
		String analyst = auth.createUser(RoleCode.ANALYST).authorization();
		UUID customerId = customerWithHistory("Bucaramanga", 7.1193, -73.1227);

		MockHttpServletResponse simulate = run(Map.of("scenario", "NORMAL", "customerId", customerId), analyst);
		MockHttpServletResponse list = customers("", analyst);

		assertThat(simulate.getStatus()).isEqualTo(403);
		assertThat(simulate.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(list.getStatus()).isEqualTo(403);
		assertThat(list.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(jdbc.sql("SELECT count(*) FROM transaction WHERE customer_id = ? AND source = 'SIMULATOR'")
			.param(customerId)
			.query(Long.class)
			.single()).isZero();
	}

	@Test
	void scoreRequestsNeverCarryScenarioOrSource() throws Exception {
		UUID customerId = customerWithHistory("Barranquilla", 10.9685, -74.7813);

		assertThat(run(Map.of("scenario", "CARD_FRAUD", "customerId", customerId, "count", 3), admin).getStatus())
			.isEqualTo(201);

		List<String> requests = STUB.requests();
		assertThat(requests).hasSize(3);
		for (String request : requests) {
			JsonNode body = json.readTree(request);
			assertThat(body.propertyNames()).doesNotContain("scenario", "source");
			assertThat(body.get("features").propertyNames()).doesNotContain("scenario", "source");
			assertThat(request).doesNotContain("\"scenario\"", "\"source\"", "CARD_FRAUD", "SIMULATOR");
		}
	}

	@Test
	void customerSearchMatchesTheCityOrFirstNameAndMasksEveryone() throws Exception {
		List<String[]> seeded = List.of(new String[] { "Valentina Ospina Restrepo", "9811223344", "Cali" },
				new String[] { "Esteban Quiroga Mejía", "9822334455", "Cali" },
				new String[] { "Xiomara Bustamante Ríos", "9944556677", "Pereira" },
				new String[] { "Rodrigo Cifuentes Lara", "9833445566", "Medellín" });
		List<UUID> ids = new ArrayList<>();
		for (String[] customer : seeded) {
			ids.add(customer(customer[2], 3.4516, -76.5320, customer[0], customer[1]));
		}
		long caliCount = jdbc.sql("SELECT count(*) FROM customer WHERE home_city = 'Cali'").query(Long.class).single();

		MockHttpServletResponse response = customers("?q=cali&size=100", admin);

		assertThat(response.getStatus()).isEqualTo(200);
		String raw = response.getContentAsString();
		JsonNode body = json.readTree(raw);
		assertThat(body.get("total").asLong()).isEqualTo(caliCount);
		List<String> found = new ArrayList<>();
		for (JsonNode item : body.get("items")) {
			assertThat(item.get("homeCity").asString()).isEqualTo("Cali");
			assertThat(item.get("maskedDocument").asString()).matches("\\*{4}.{0,4}");
			assertThat(item.propertyNames()).containsExactlyInAnyOrder("id", "maskedName", "maskedDocument",
					"homeCity", "createdAt");
			found.add(item.get("id").asString());
		}
		assertThat(found).hasSize((int) caliCount).contains(ids.get(0).toString(), ids.get(1).toString());
		// Postgres orders uuids byte by byte, which is the order of their lowercase strings.
		assertThat(found).isSorted();
		assertThat(raw).contains("Valentina O*** R***", "****3344");
		for (String[] customer : seeded) {
			assertThat(raw).doesNotContain(customer[0], customer[1]);
		}

		JsonNode page = json.readTree(customers("?q=CALI&page=1&size=1", admin).getContentAsString());
		assertThat(page.get("page").asInt()).isEqualTo(1);
		assertThat(page.get("size").asInt()).isEqualTo(1);
		assertThat(page.get("total").asLong()).isEqualTo(caliCount);
		assertThat(page.get("items").size()).isEqualTo(1);
		assertThat(page.at("/items/0/id").asString()).isEqualTo(found.get(1));

		JsonNode byName = json.readTree(customers("?q=xiomara", admin).getContentAsString());
		assertThat(byName.get("total").asLong()).isEqualTo(1);
		assertThat(byName.at("/items/0/id").asString()).isEqualTo(ids.get(2).toString());
		assertThat(byName.at("/items/0/maskedName").asString()).isEqualTo("Xiomara B*** R***");

		assertThat(json.readTree(customers("?q=4455667", admin).getContentAsString()).get("total").asLong())
			.isZero();
		assertThat(json.readTree(customers("?q=Bustamante", admin).getContentAsString()).get("total").asLong())
			.isZero();
		assertThat(json.readTree(customers("?q=%25", admin).getContentAsString()).get("total").asLong()).isZero();
	}

	private void assertAtoIsBlocked(boolean degraded) throws Exception {
		UUID customerId = customerWithHistory("Pereira", 4.8133, -75.6961);

		MockHttpServletResponse response = run(Map.of("scenario", "ATO", "customerId", customerId), admin);

		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode body = json.readTree(response.getContentAsString());
		List<String> types = new ArrayList<>();
		body.get("sessionEvents").forEach(event -> types.add(event.get("eventType").asString()));
		assertThat(types).containsExactly("LOGIN_FAILED", "LOGIN_FAILED", "LOGIN_FAILED", "LOGIN_OK",
				"PASSWORD_CHANGED", "DEVICE_REGISTERED");
		JsonNode results = body.get("results");
		assertThat(results.size()).isEqualTo(2);
		for (JsonNode result : results) {
			assertThat(result.at("/transaction/type").asString()).isEqualTo("TRANSFER");
			JsonNode decision = result.get("decision");
			JsonNode features = decision.get("features");
			assertThat(features.get("is_new_device").asBoolean()).isTrue();
			assertThat(features.get("failed_logins_1h").asInt()).isEqualTo(3);
			assertThat(features.get("password_changed_24h").asBoolean()).isTrue();
			assertThat(features.get("km_from_home").asDouble()).isGreaterThanOrEqualTo(300);
			assertThat(decision.get("verdict").asString()).isEqualTo("BLOCK");
			assertThat(decision.get("degraded").asBoolean()).isEqualTo(degraded);
			List<String> matched = new ArrayList<>();
			decision.get("ruleHits").forEach(hit -> {
				if (hit.get("matched").asBoolean()) {
					matched.add(hit.get("ruleCode").asString());
				}
			});
			assertThat(matched).contains("ATO_FAILED_LOGINS");
		}
	}

	/** A customer of {@code city} with four DEBITs on one device in the last days, 100,000 COP on average. */
	private UUID customerWithHistory(String city, double latitude, double longitude) {
		UUID customerId = customer(city, latitude, longitude, "María Fernanda Gómez", "1144094821");
		UUID deviceId = jdbc.sql("INSERT INTO device (fingerprint, os) VALUES (?, 'ANDROID') RETURNING id")
			.param("fp-" + UUID.randomUUID())
			.query(UUID.class)
			.single();
		long[] amounts = { 80_000, 120_000, 100_000, 100_000 };
		for (int i = 0; i < amounts.length; i++) {
			jdbc.sql("""
					INSERT INTO transaction (customer_id, device_id, type, category, amount, latitude, longitude,
					    counterparty, source, scenario, idempotency_key, occurred_at)
					VALUES (?, ?, 'DEBIT', 'grocery_pos', ?, ?, ?, 'Tienda La Esquina', 'SEED_DATASET', 'NORMAL', ?, ?)""")
				.param(customerId)
				.param(deviceId)
				.param(amounts[i])
				.param(latitude)
				.param(longitude)
				.param(UUID.randomUUID().toString())
				.param(utc(Instant.now().minus(Duration.ofDays(2 + i))))
				.update();
		}
		return customerId;
	}

	// An account well past its first days.
	private UUID customer(String city, double latitude, double longitude, String fullName, String document) {
		return jdbc.sql("""
				INSERT INTO customer (full_name, document_number, country, home_city, home_latitude, home_longitude,
				    created_at)
				VALUES (?, ?, 'CO', ?, ?, ?, ?)
				RETURNING id""")
			.param(fullName)
			.param(document)
			.param(city)
			.param(latitude)
			.param(longitude)
			.param(utc(Instant.parse("2025-01-01T00:00:00Z")))
			.query(UUID.class)
			.single();
	}

	private static OffsetDateTime utc(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}

	private MockHttpServletResponse run(Map<String, Object> request, String authorization) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>(request);
		return mvc
			.perform(post("/api/v1/simulator/runs").contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, authorization)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body)))
			.andReturn()
			.getResponse();
	}

	private MockHttpServletResponse customers(String query, String authorization) throws Exception {
		return mvc
			.perform(get("/api/v1/customers" + query).contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, authorization))
			.andReturn()
			.getResponse();
	}

	/** A fixed seed, so every run generates the same amounts, choices and offsets. */
	@TestConfiguration(proxyBeanMethods = false)
	static class SeededRandom {

		@Bean
		@Primary
		RandomGenerator seededRandom() {
			return new Random(20261129L);
		}

	}

	/** A scoring-service on an ephemeral port that answers a fixed score, or 503, and records score requests. */
	static final class StubScoringService {

		private final HttpServer server;

		private final List<String> requests = new CopyOnWriteArrayList<>();

		private volatile Double score;

		private StubScoringService(HttpServer server) {
			this.server = server;
		}

		static StubScoringService start() {
			try {
				HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
				StubScoringService stub = new StubScoringService(server);
				server.setExecutor(Executors.newCachedThreadPool());
				server.createContext("/score", stub::handle);
				server.start();
				return stub;
			}
			catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		}

		String baseUrl() {
			return "http://127.0.0.1:" + server.getAddress().getPort();
		}

		void answer(double score) {
			this.score = score;
		}

		void unavailable() {
			score = null;
		}

		void clear() {
			requests.clear();
		}

		List<String> requests() {
			return List.copyOf(requests);
		}

		private void handle(HttpExchange exchange) throws IOException {
			try (exchange) {
				String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				requests.add(request);
				Double current = score;
				if (current == null) {
					send(exchange, 503, "application/problem+json", "{\"title\":\"No model loaded\",\"status\":503}");
				}
				else {
					String transactionId = JsonMapper.builder().build().readTree(request).get("transactionId").asString();
					send(exchange, 200, "application/json", "{\"score\":" + current
							+ ",\"modelVersion\":\"v1\",\"latencyMs\":3,\"transactionId\":\"" + transactionId + "\"}");
				}
			}
		}

		private static void send(HttpExchange exchange, int status, String contentType, String body)
				throws IOException {
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", contentType);
			exchange.sendResponseHeaders(status, bytes.length);
			exchange.getResponseBody().write(bytes);
		}

	}

}
