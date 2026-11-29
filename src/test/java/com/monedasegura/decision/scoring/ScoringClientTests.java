package com.monedasegura.decision.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.feature.FeatureCatalog;
import com.monedasegura.decision.feature.FeatureVector;
import com.monedasegura.decision.scoring.ScoreOutcome.Reason;
import com.monedasegura.decision.scoring.ScoreOutcome.Scored;
import com.monedasegura.decision.scoring.ScoreOutcome.Unavailable;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(OutputCaptureExtension.class)
class ScoringClientTests {

	private static final String TOKEN = "test-only-scoring-token-4f1c";

	private static final Duration OPEN_DURATION = Duration.ofMillis(300);

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final StubScoringService stub = new StubScoringService();

	// The first call in a JVM loads the HTTP client and Jackson, which can take longer than the 150 ms timeout.
	@BeforeAll
	static void warmUp() throws IOException {
		StubScoringService warmUpStub = new StubScoringService();
		warmUpStub.start();
		try {
			ScoringProperties properties = properties(warmUpStub.baseUrl());
			new ScoringClient(new ScoringProperties(properties.baseUrl(), TOKEN, Duration.ofSeconds(10),
					Duration.ofSeconds(10), properties.breaker()))
				.score(UUID.randomUUID(), features());
		}
		finally {
			warmUpStub.stop();
		}
	}

	@BeforeEach
	void startStub() throws IOException {
		stub.start();
	}

	@AfterEach
	void stopStub() {
		stub.stop();
	}

	@Test
	void okReturnsTheScoreAndSendsTheTokenAndTheFeatures() {
		stub.answer(Mode.OK);
		UUID transactionId = UUID.randomUUID();

		ScoreOutcome outcome = client(stub.baseUrl()).score(transactionId, features());

		assertThat(outcome).isEqualTo(new Scored(0.93, "v3", 4));
		assertThat(stub.requests()).isEqualTo(1);
		assertThat(stub.lastMethod()).isEqualTo("POST");
		assertThat(stub.lastPath()).isEqualTo("/score");
		assertThat(stub.lastHeaders().getFirst("X-Service-Token")).isEqualTo(TOKEN);
		assertThat(stub.lastHeaders().getFirst("Content-Type")).startsWith("application/json");
		JsonNode body = JSON.readTree(stub.lastBody());
		assertThat(body.propertyNames()).containsExactlyInAnyOrder("transactionId", "features");
		assertThat(body.get("transactionId").asString()).isEqualTo(transactionId.toString());
		assertThat(body.get("features").propertyNames()).containsExactlyElementsOf(FeatureCatalog.vectorNames())
			.hasSize(19)
			.doesNotContain("scenario", "source");
	}

	@Test
	void slowAnswerTimesOutWithinTheScoreTimeout() {
		ScoringClient client = client(stub.baseUrl());
		stub.answer(Mode.OK);
		client.score(UUID.randomUUID(), features());
		stub.answer(Mode.SLOW);

		long start = System.nanoTime();
		ScoreOutcome outcome = client.score(UUID.randomUUID(), features());
		Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

		assertThat(outcome).isEqualTo(new Unavailable(Reason.TIMEOUT));
		assertThat(elapsed).isLessThan(Duration.ofMillis(300));
	}

	@Test
	void noAnswerTimesOut() {
		stub.answer(Mode.NO_ANSWER);

		assertThat(client(stub.baseUrl()).score(UUID.randomUUID(), features()))
			.isEqualTo(new Unavailable(Reason.TIMEOUT));
	}

	@Test
	void serviceUnavailableMeansNoModel() {
		stub.answer(Mode.NO_MODEL);

		assertThat(client(stub.baseUrl()).score(UUID.randomUUID(), features()))
			.isEqualTo(new Unavailable(Reason.NO_MODEL));
	}

	@Test
	void serverErrorIsAnError() {
		stub.answer(Mode.SERVER_ERROR);

		assertThat(client(stub.baseUrl()).score(UUID.randomUUID(), features()))
			.isEqualTo(new Unavailable(Reason.ERROR));
	}

	@Test
	void unparseableOkIsAnErrorThatCountsAsAFailure() {
		stub.answer(Mode.GARBAGE);
		ScoringClient client = client(stub.baseUrl());

		for (int i = 0; i < 10; i++) {
			assertThat(client.score(UUID.randomUUID(), features())).isEqualTo(new Unavailable(Reason.ERROR));
		}

		assertThat(client.status().state()).isEqualTo(CircuitBreaker.State.OPEN);
	}

	@Test
	void closedPortIsAnError() throws IOException {
		int port;
		try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			port = socket.getLocalPort();
		}

		assertThat(client("http://127.0.0.1:" + port).score(UUID.randomUUID(), features()))
			.isEqualTo(new Unavailable(Reason.ERROR));
	}

	@Test
	void badRequestIsAnErrorThatDoesNotTripTheBreaker(CapturedOutput output) {
		stub.answer(Mode.BAD_REQUEST);
		ScoringClient client = client(stub.baseUrl());
		UUID transactionId = UUID.randomUUID();

		assertThat(client.score(transactionId, features())).isEqualTo(new Unavailable(Reason.ERROR));
		assertThat(output).contains("status 400").contains(transactionId.toString()).doesNotContain(TOKEN);

		for (int i = 1; i < 10; i++) {
			assertThat(client.score(UUID.randomUUID(), features())).isEqualTo(new Unavailable(Reason.ERROR));
		}
		assertThat(stub.requests()).isEqualTo(10);
		assertThat(client.status().state()).isEqualTo(CircuitBreaker.State.CLOSED);
		assertThat(output).doesNotContain(TOKEN);
	}

	@Test
	void failuresOpenTheBreakerAndThenNoRequestIsSent() {
		ScoringClient client = client(stub.baseUrl());
		Instant createdAt = client.status().lastStateChangeAt();
		stub.answer(Mode.NO_MODEL);
		for (int i = 0; i < 5; i++) {
			client.score(UUID.randomUUID(), features());
		}
		stub.answer(Mode.SERVER_ERROR);
		for (int i = 0; i < 5; i++) {
			client.score(UUID.randomUUID(), features());
		}

		assertThat(client.status().state()).isEqualTo(CircuitBreaker.State.OPEN);
		assertThat(client.status().lastStateChangeAt()).isAfter(createdAt);
		assertThat(stub.requests()).isEqualTo(10);

		assertThat(client.score(UUID.randomUUID(), features())).isEqualTo(new Unavailable(Reason.CIRCUIT_OPEN));
		assertThat(stub.requests()).isEqualTo(10);
	}

	@Test
	void successfulHalfOpenCallsCloseTheBreaker() throws InterruptedException {
		ScoringClient client = client(stub.baseUrl());
		stub.answer(Mode.SERVER_ERROR);
		for (int i = 0; i < 10; i++) {
			client.score(UUID.randomUUID(), features());
		}
		assertThat(client.status().state()).isEqualTo(CircuitBreaker.State.OPEN);

		Thread.sleep(OPEN_DURATION.plusMillis(100));
		stub.answer(Mode.OK);
		for (int i = 0; i < 3; i++) {
			assertThat(client.score(UUID.randomUUID(), features())).isEqualTo(new Scored(0.93, "v3", 4));
		}

		assertThat(client.status().state()).isEqualTo(CircuitBreaker.State.CLOSED);
	}

	@Test
	void toStringMasksTheToken() {
		assertThat(properties(stub.baseUrl()).toString()).doesNotContain(TOKEN).contains("token=****");
	}

	private static ScoringClient client(String baseUrl) {
		return new ScoringClient(properties(baseUrl));
	}

	private static ScoringProperties properties(String baseUrl) {
		return new ScoringProperties(baseUrl, TOKEN, Duration.ofMillis(150), Duration.ofMillis(100),
				new ScoringProperties.Breaker(20, 10, 50, Duration.ofMillis(120), 50, OPEN_DURATION, 3));
	}

	private static FeatureVector features() {
		Map<String, Object> values = new HashMap<>();
		values.put("amount", 50000.0);
		values.put("amount_vs_avg_30d", 0.625);
		values.put("spend_24h", 200000.0);
		values.put("tx_count_5m", 3);
		values.put("tx_count_1h", 4);
		values.put("same_amount_counterparty_10m", 1);
		values.put("minutes_since_prev", 1.5);
		values.put("km_from_home", 12.25);
		values.put("km_from_prev", 0.0);
		values.put("implied_speed_kmh", 0.0);
		values.put("hour_of_day", 23);
		values.put("is_night", true);
		values.put("category", "shopping_net");
		values.put("is_new_device", false);
		values.put("device_age_days", 10.0);
		values.put("customers_on_device", 2);
		values.put("failed_logins_1h", 2);
		values.put("password_changed_24h", true);
		values.put("account_age_days", 100.0);
		return FeatureVector.of(values);
	}

	enum Mode {

		OK, SLOW, NO_ANSWER, NO_MODEL, SERVER_ERROR, BAD_REQUEST, GARBAGE

	}

	/**
	 * A scoring-service on an ephemeral port that answers as told and records what it received.
	 */
	static final class StubScoringService {

		private final AtomicInteger requests = new AtomicInteger();

		private final CountDownLatch released = new CountDownLatch(1);

		private volatile Mode mode = Mode.OK;

		private volatile String lastMethod;

		private volatile String lastPath;

		private volatile Headers lastHeaders;

		private volatile String lastBody;

		private HttpServer server;

		private ExecutorService executor;

		void start() throws IOException {
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			executor = Executors.newCachedThreadPool();
			server.setExecutor(executor);
			server.createContext("/", this::handle);
			server.start();
		}

		void stop() {
			released.countDown();
			server.stop(0);
			executor.shutdownNow();
		}

		String baseUrl() {
			return "http://127.0.0.1:" + server.getAddress().getPort();
		}

		void answer(Mode mode) {
			this.mode = mode;
		}

		int requests() {
			return requests.get();
		}

		String lastMethod() {
			return lastMethod;
		}

		String lastPath() {
			return lastPath;
		}

		Headers lastHeaders() {
			return lastHeaders;
		}

		String lastBody() {
			return lastBody;
		}

		private void handle(HttpExchange exchange) throws IOException {
			requests.incrementAndGet();
			lastMethod = exchange.getRequestMethod();
			lastPath = exchange.getRequestURI().getPath();
			lastHeaders = exchange.getRequestHeaders();
			lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			try {
				switch (mode) {
					case OK -> send(exchange, 200, "application/json", okBody());
					case SLOW -> {
						Thread.sleep(1000);
						send(exchange, 200, "application/json", okBody());
					}
					case NO_ANSWER -> released.await();
					case NO_MODEL -> send(exchange, 503, "application/problem+json",
							"{\"title\":\"No model loaded\",\"status\":503}");
					case SERVER_ERROR -> send(exchange, 500, "application/problem+json",
							"{\"title\":\"Internal Server Error\",\"status\":500}");
					case BAD_REQUEST -> send(exchange, 400, "application/problem+json",
							"{\"title\":\"Bad Request\",\"status\":400}");
					case GARBAGE -> send(exchange, 200, "application/json", "{not json");
				}
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			finally {
				exchange.close();
			}
		}

		private String okBody() {
			String transactionId = JSON.readTree(lastBody).get("transactionId").asString();
			return "{\"transactionId\":\"" + transactionId + "\",\"score\":0.93,\"modelVersion\":\"v3\","
					+ "\"latencyMs\":4}";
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
