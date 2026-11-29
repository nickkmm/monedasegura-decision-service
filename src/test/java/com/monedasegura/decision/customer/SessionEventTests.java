package com.monedasegura.decision.customer;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, SessionEventTests.EventRecorder.class })
class SessionEventTests {

	private static final StubScoringService STUB = StubScoringService.start();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private CustomerRepository customers;

	@Autowired
	private SessionEventService service;

	@Autowired
	private EventRecorder events;

	private String admin;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", STUB::baseUrl);
		registry.add("scoring.score-timeout", () -> "5s");
		registry.add("scoring.connect-timeout", () -> "1s");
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
		events.clear();
	}

	@Test
	void aNewEventIs201AndStoresOneRow() throws Exception {
		UUID customerId = customer();
		String key = newKey();
		Instant occurredAt = Instant.parse("2026-11-20T15:00:00.123456Z");
		Map<String, Object> body = body(customerId, "fp-" + UUID.randomUUID(), "LOGIN_FAILED");
		body.put("ipAddress", "10.0.0.7");
		body.put("occurredAt", occurredAt.toString());

		MockHttpServletResponse response = submit(key, body, admin);

		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode event = json.readTree(response.getContentAsString());
		assertThat(event.propertyNames()).containsExactlyInAnyOrder("id", "customerId", "deviceId", "eventType",
				"ipAddress", "occurredAt");
		assertThat(event.get("id").isNull()).isFalse();
		assertThat(event.get("deviceId").isNull()).isFalse();
		assertThat(event.get("customerId").asString()).isEqualTo(customerId.toString());
		assertThat(event.get("eventType").asString()).isEqualTo("LOGIN_FAILED");
		assertThat(event.get("ipAddress").asString()).isEqualTo("10.0.0.7");
		assertThat(Instant.parse(event.get("occurredAt").asString())).isEqualTo(occurredAt);
		assertThat(rows(key)).isEqualTo(1);
		assertThat(jdbc.sql("SELECT host(ip_address) FROM session_event WHERE idempotency_key = ?")
			.param(key)
			.query(String.class)
			.single()).isEqualTo("10.0.0.7");
	}

	@Test
	void replayIs200WithTheStoredEvent() throws Exception {
		String key = newKey();
		Map<String, Object> body = body(customer(), "fp-" + UUID.randomUUID(), "LOGIN_FAILED");
		body.put("ipAddress", "10.0.0.7");
		body.put("occurredAt", "2026-11-20T15:00:00Z");
		MockHttpServletResponse first = submit(key, body, admin);
		assertThat(first.getStatus()).isEqualTo(201);

		MockHttpServletResponse replay = submit(key, body, admin);

		assertThat(replay.getStatus()).isEqualTo(200);
		assertThat(json.readTree(replay.getContentAsString())).isEqualTo(json.readTree(first.getContentAsString()));
		assertThat(rows(key)).isEqualTo(1);
	}

	@Test
	void aReusedKeyWithDifferentFieldsIs422() throws Exception {
		String key = newKey();
		String fingerprint = "fp-" + UUID.randomUUID();
		Map<String, Object> body = body(customer(), fingerprint, "LOGIN_FAILED");
		assertThat(submit(key, body, admin).getStatus()).isEqualTo(201);

		Map<String, Object> otherType = new LinkedHashMap<>(body);
		otherType.put("eventType", "LOGIN_OK");
		Map<String, Object> otherDevice = new LinkedHashMap<>(body);
		otherDevice.put("deviceFingerprint", "fp-" + UUID.randomUUID());

		for (Map<String, Object> changed : List.of(otherType, otherDevice)) {
			MockHttpServletResponse response = submit(key, changed, admin);
			assertThat(response.getStatus()).isEqualTo(422);
			assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		}
		Map<String, Object> stored = jdbc
			.sql("SELECT e.event_type, d.fingerprint FROM session_event e JOIN device d ON d.id = e.device_id "
					+ "WHERE e.idempotency_key = ?")
			.param(key)
			.query()
			.singleRow();
		assertThat(stored.get("event_type")).isEqualTo("LOGIN_FAILED");
		assertThat(stored.get("fingerprint")).isEqualTo(fingerprint);
	}

	@Test
	void anUnknownCustomerIs400OnCustomerId() throws Exception {
		String key = newKey();
		String fingerprint = "fp-" + UUID.randomUUID();

		MockHttpServletResponse response = submit(key, body(UUID.randomUUID(), fingerprint, "LOGIN_OK"), admin);

		assertBadRequest(response, "customerId");
		assertThat(rows(key)).isZero();
		assertThat(jdbc.sql("SELECT count(*) FROM device WHERE fingerprint = ?")
			.param(fingerprint)
			.query(Long.class)
			.single()).isZero();
	}

	@Test
	void anIpAddressMustBeIpv4() throws Exception {
		UUID customerId = customer();
		for (String ip : List.of("not-an-ip", "2001:db8::1", "10.0.0.0/8", "256.1.1.1")) {
			String key = newKey();
			Map<String, Object> body = body(customerId, "fp-" + UUID.randomUUID(), "LOGIN_OK");
			body.put("ipAddress", ip);

			assertBadRequest(submit(key, body, admin), "ipAddress");
			assertThat(rows(key)).isZero();
		}

		String key = newKey();
		MockHttpServletResponse withoutIp = submit(key, body(customerId, "fp-" + UUID.randomUUID(), "LOGIN_OK"),
				admin);

		assertThat(withoutIp.getStatus()).isEqualTo(201);
		assertThat(json.readTree(withoutIp.getContentAsString()).get("ipAddress").isNull()).isTrue();
		assertThat(jdbc.sql("SELECT count(*) FROM session_event WHERE idempotency_key = ? AND ip_address IS NULL")
			.param(key)
			.query(Long.class)
			.single()).isEqualTo(1);
	}

	@Test
	void missingOrOversizedFieldsAre400() throws Exception {
		UUID customerId = customer();
		Map<String, Object> noType = body(customerId, "fp-" + UUID.randomUUID(), "LOGIN_OK");
		noType.remove("eventType");
		Map<String, Object> noCustomer = body(customerId, "fp-" + UUID.randomUUID(), "LOGIN_OK");
		noCustomer.remove("customerId");
		Map<String, Object> longFingerprint = body(customerId, "f".repeat(65), "LOGIN_OK");

		assertBadRequest(submit(newKey(), noType, admin), "eventType");
		assertBadRequest(submit(newKey(), noCustomer, admin), "customerId");
		assertBadRequest(submit(newKey(), longFingerprint, admin), "deviceFingerprint");
	}

	@Test
	void theDefaultTimestampRegistersTheDeviceAndAKnownFingerprintIsReused() throws Exception {
		UUID customerId = customer();
		String fingerprint = "fp-" + UUID.randomUUID();
		Instant before = Instant.now();

		MockHttpServletResponse response = submit(newKey(), body(customerId, fingerprint, "DEVICE_REGISTERED"),
				admin);

		Instant after = Instant.now();
		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode event = json.readTree(response.getContentAsString());
		Instant occurredAt = Instant.parse(event.get("occurredAt").asString());
		assertThat(occurredAt).isBetween(before.minusNanos(1_000), after);
		Map<String, Object> device = jdbc.sql("SELECT id, os, first_seen_at FROM device WHERE fingerprint = ?")
			.param(fingerprint)
			.query()
			.singleRow();
		assertThat(device.get("id").toString()).isEqualTo(event.get("deviceId").asString());
		assertThat(device.get("os")).isNull();
		assertThat(((Timestamp) device.get("first_seen_at")).toInstant()).isEqualTo(occurredAt);

		MockHttpServletResponse second = submit(newKey(), body(customerId, fingerprint, "LOGIN_OK"), admin);

		assertThat(second.getStatus()).isEqualTo(201);
		assertThat(json.readTree(second.getContentAsString()).get("deviceId")).isEqualTo(event.get("deviceId"));
		assertThat(jdbc.sql("SELECT count(*) FROM device WHERE fingerprint = ?")
			.param(fingerprint)
			.query(Long.class)
			.single()).isEqualTo(1);
	}

	@Test
	void failedLoginsAndAPasswordChangeBlockATransactionOnANewDevice() throws Exception {
		STUB.answer(0.1, "v1");
		UUID customerId = customer();
		String deviceA = "fp-" + UUID.randomUUID();
		Instant start = Instant.parse("2026-11-21T10:00:00Z");
		for (int i = 0; i < 3; i++) {
			assertThat(submit(newKey(), event(customerId, deviceA, "LOGIN_FAILED", start.plusSeconds(60L * i)), admin)
				.getStatus()).isEqualTo(201);
		}
		Instant last = start.plusSeconds(240);
		assertThat(submit(newKey(), event(customerId, deviceA, "PASSWORD_CHANGED", last), admin).getStatus())
			.isEqualTo(201);

		MockHttpServletResponse response = transaction(customerId, "fp-" + UUID.randomUUID(), last.plusSeconds(300));

		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode decision = json.readTree(response.getContentAsString()).get("decision");
		JsonNode features = decision.get("features");
		assertThat(features.get("failed_logins_1h").asInt()).isEqualTo(3);
		assertThat(features.get("password_changed_24h").asBoolean()).isTrue();
		assertThat(features.get("is_new_device").asBoolean()).isTrue();
		assertThat(decision.get("verdict").asString()).isEqualTo("BLOCK");
		List<String> matched = new ArrayList<>();
		decision.get("ruleHits").forEach(hit -> {
			if (hit.get("matched").asBoolean()) {
				matched.add(hit.get("ruleCode").asString());
			}
		});
		assertThat(matched).contains("ATO_FAILED_LOGINS");
	}

	@Test
	void aDeviceSeenOnlyInASessionEventIsNotNew() throws Exception {
		STUB.answer(0.1, "v1");
		UUID customerId = customer();
		String fingerprint = "fp-" + UUID.randomUUID();
		Instant loggedIn = Instant.parse("2026-11-22T10:00:00Z");
		assertThat(submit(newKey(), event(customerId, fingerprint, "LOGIN_OK", loggedIn), admin).getStatus())
			.isEqualTo(201);

		MockHttpServletResponse response = transaction(customerId, fingerprint, loggedIn.plusSeconds(300));

		assertThat(response.getStatus()).isEqualTo(201);
		assertThat(json.readTree(response.getContentAsString())
			.at("/decision/features/is_new_device")
			.asBoolean()).isFalse();
	}

	@Test
	void theCommittedEventIsPublishedOnlyForANewRow() throws Exception {
		UUID customerId = customer();
		String key = newKey();
		Map<String, Object> body = event(customerId, "fp-" + UUID.randomUUID(), "LOGIN_FAILED",
				Instant.parse("2026-11-23T10:00:00Z"));

		JsonNode created = json.readTree(submit(key, body, admin).getContentAsString());

		assertThat(events.sessionEvents()).hasSize(1);
		SessionEventCommittedEvent committed = events.sessionEvents().get(0);
		assertThat(committed.sessionEventId()).isEqualTo(UUID.fromString(created.get("id").asString()));
		assertThat(committed.customerId()).isEqualTo(customerId);
		assertThat(committed.eventType()).isEqualTo(SessionEventType.LOGIN_FAILED);
		assertThat(committed.occurredAt()).isEqualTo(Instant.parse(created.get("occurredAt").asString()));

		assertThat(submit(key, body, admin).getStatus()).isEqualTo(200);
		Map<String, Object> changed = new LinkedHashMap<>(body);
		changed.put("eventType", "LOGIN_OK");
		assertThat(submit(key, changed, admin).getStatus()).isEqualTo(422);
		assertThat(submit(newKey(), body(UUID.randomUUID(), "fp-" + UUID.randomUUID(), "LOGIN_OK"), admin)
			.getStatus()).isEqualTo(400);

		assertThat(events.sessionEvents()).hasSize(1);
	}

	@Test
	void concurrentDuplicatesStoreOneRow() throws Exception {
		UUID customerId = customer();
		String key = newKey();
		SessionEventInput input = new SessionEventInput(customerId, "fp-" + UUID.randomUUID(),
				SessionEventType.LOGIN_FAILED, "10.0.0.8", Instant.parse("2026-11-24T10:00:00Z"));
		CountDownLatch ready = new CountDownLatch(2);
		Callable<SessionEventSubmission> task = () -> {
			ready.countDown();
			ready.await();
			return service.submit(input, key);
		};
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			Future<SessionEventSubmission> first = executor.submit(task);
			Future<SessionEventSubmission> second = executor.submit(task);
			SessionEventSubmission a = first.get(30, TimeUnit.SECONDS);
			SessionEventSubmission b = second.get(30, TimeUnit.SECONDS);

			assertThat(a.event()).isEqualTo(b.event());
			assertThat(List.of(a.replay(), b.replay())).containsExactlyInAnyOrder(true, false);
		}
		finally {
			executor.shutdownNow();
		}
		assertThat(rows(key)).isEqualTo(1);
		assertThat(events.sessionEvents()).hasSize(1);
	}

	@Test
	void withoutSimulatorRunIs403AndWithoutATokenIs401() throws Exception {
		String key = newKey();
		Map<String, Object> body = body(customer(), "fp-" + UUID.randomUUID(), "LOGIN_OK");

		MockHttpServletResponse forbidden = submit(key, body, auth.createUser(RoleCode.ANALYST).authorization());
		MockHttpServletResponse anonymous = submit(key, body, null);

		assertThat(forbidden.getStatus()).isEqualTo(403);
		assertThat(forbidden.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(anonymous.getStatus()).isEqualTo(401);
		assertThat(rows(key)).isZero();
	}

	@Test
	void aMissingOrShortIdempotencyKeyIs400() throws Exception {
		Map<String, Object> body = body(customer(), "fp-" + UUID.randomUUID(), "LOGIN_OK");

		MockHttpServletResponse missing = submit(null, body, admin);
		MockHttpServletResponse shortKey = submit("1234567", body, admin);

		assertThat(missing.getStatus()).isEqualTo(400);
		assertThat(missing.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(shortKey.getStatus()).isEqualTo(400);
		assertThat(shortKey.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(rows("1234567")).isZero();
	}

	private void assertBadRequest(MockHttpServletResponse response, String field) throws Exception {
		assertThat(response.getStatus()).isEqualTo(400);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		List<String> fields = new ArrayList<>();
		json.readTree(response.getContentAsString()).get("errors").forEach(e -> fields.add(e.get("field").asString()));
		assertThat(fields).contains(field);
	}

	private long rows(String key) {
		return jdbc.sql("SELECT count(*) FROM session_event WHERE idempotency_key = ?")
			.param(key)
			.query(Long.class)
			.single();
	}

	private UUID customer() {
		Customer customer = new Customer();
		customer.setFullName("María Fernanda Gómez");
		customer.setDocumentNumber("1144094821");
		customer.setCountry("CO");
		customer.setHomeCity("Cali");
		customer.setHomeLatitude(3.4516);
		customer.setHomeLongitude(-76.5320);
		customers.save(customer);
		// An account well past its first days, so the seed rules see an established customer.
		jdbc.sql("UPDATE customer SET created_at = ? WHERE id = ?")
			.param(Instant.parse("2025-01-01T00:00:00Z").atOffset(ZoneOffset.UTC))
			.param(customer.getId())
			.update();
		return customer.getId();
	}

	private static Map<String, Object> body(UUID customerId, String fingerprint, String eventType) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", customerId.toString());
		body.put("deviceFingerprint", fingerprint);
		body.put("eventType", eventType);
		return body;
	}

	private static Map<String, Object> event(UUID customerId, String fingerprint, String eventType,
			Instant occurredAt) {
		Map<String, Object> body = body(customerId, fingerprint, eventType);
		body.put("occurredAt", occurredAt.toString());
		return body;
	}

	private static String newKey() {
		return UUID.randomUUID().toString();
	}

	private MockHttpServletResponse submit(String key, Map<String, Object> body, String authorization)
			throws Exception {
		MockHttpServletRequestBuilder request = post("/api/v1/session-events").contextPath("/api/v1")
			.contentType(MediaType.APPLICATION_JSON)
			.content(json.writeValueAsString(body));
		if (authorization != null) {
			request.header(HttpHeaders.AUTHORIZATION, authorization);
		}
		if (key != null) {
			request.header("Idempotency-Key", key);
		}
		return mvc.perform(request).andReturn().getResponse();
	}

	private MockHttpServletResponse transaction(UUID customerId, String fingerprint, Instant occurredAt)
			throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", customerId.toString());
		body.put("deviceFingerprint", fingerprint);
		body.put("type", "TRANSFER");
		body.put("category", "shopping_net");
		body.put("amount", 50_000);
		body.put("latitude", 3.4516);
		body.put("longitude", -76.5320);
		body.put("counterparty", "ACC-123456");
		body.put("occurredAt", occurredAt.toString());
		return mvc
			.perform(post("/api/v1/transactions").contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, admin)
				.header("Idempotency-Key", newKey())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body)))
			.andReturn()
			.getResponse();
	}

	/** Records the committed session events, as a post-commit listener would see them. */
	@TestComponent
	static class EventRecorder {

		private final List<SessionEventCommittedEvent> sessionEvents = new CopyOnWriteArrayList<>();

		@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
		void onSessionEvent(SessionEventCommittedEvent event) {
			sessionEvents.add(event);
		}

		List<SessionEventCommittedEvent> sessionEvents() {
			return sessionEvents;
		}

		void clear() {
			sessionEvents.clear();
		}

	}

	/** A scoring-service on an ephemeral port that answers a fixed score. */
	static final class StubScoringService {

		private final HttpServer server;

		private volatile String answer = "{\"score\":0.1,\"modelVersion\":\"v1\",\"latencyMs\":3";

		private StubScoringService(HttpServer server) {
			this.server = server;
		}

		static StubScoringService start() {
			try {
				HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
				StubScoringService stub = new StubScoringService(server);
				server.setExecutor(Executors.newCachedThreadPool());
				server.createContext("/", stub::handle);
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

		void answer(double score, String modelVersion) {
			answer = "{\"score\":" + score + ",\"modelVersion\":\"" + modelVersion + "\",\"latencyMs\":3";
		}

		private void handle(HttpExchange exchange) throws IOException {
			String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			try {
				String transactionId = JsonMapper.builder().build().readTree(request).get("transactionId").asString();
				byte[] bytes = (answer + ",\"transactionId\":\"" + transactionId + "\"}")
					.getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().set("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, bytes.length);
				exchange.getResponseBody().write(bytes);
			}
			finally {
				exchange.close();
			}
		}

	}

}
