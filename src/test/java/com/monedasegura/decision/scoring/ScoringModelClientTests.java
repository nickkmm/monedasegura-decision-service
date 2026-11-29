package com.monedasegura.decision.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.feature.FeatureVector;
import com.monedasegura.decision.model.ModelTrigger;
import com.monedasegura.decision.scoring.ActivationOutcome.Failed;
import com.monedasegura.decision.scoring.ActivationOutcome.Loaded;
import com.monedasegura.decision.scoring.ActivationOutcome.Reason;
import com.monedasegura.decision.scoring.HealthOutcome.Reported;
import com.monedasegura.decision.scoring.RetrainOutcome.Rejected;
import com.monedasegura.decision.scoring.RetrainOutcome.Trained;
import com.monedasegura.decision.scoring.RetrainOutcome.Unavailable;
import com.monedasegura.decision.scoring.RetrainOutcome.VersionExists;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(OutputCaptureExtension.class)
class ScoringModelClientTests {

	private static final String TOKEN = "test-only-scoring-token-9b2e";

	private static final String SHA = "a".repeat(64);

	private static final Duration SHORT_TIMEOUT = Duration.ofMillis(1000);

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final ScoringStub stub = new ScoringStub();

	private ScoringModelClient client;

	@BeforeEach
	void start() {
		stub.start();
		client = client(stub.baseUrl());
	}

	@AfterEach
	void stop() {
		stub.stop();
	}

	@Test
	void setActiveModelOkLoadsTheVersionAndSendsExactlyTheContractBody() {
		stub.answer("PUT", "/active-model", 200, "{\"version\":\"v4\",\"loadedAt\":\"2026-11-29T10:00:00Z\"}");

		ActivationOutcome outcome = client.setActiveModel("v4", "s3://models/v4/model.txt", SHA);

		assertThat(outcome).isEqualTo(new Loaded("v4"));
		ScoringStub.Request request = stub.requests("PUT", "/active-model").getFirst();
		assertThat(request.headers().getFirst("X-Service-Token")).isEqualTo(TOKEN);
		assertThat(request.headers().getFirst("Content-Type")).startsWith("application/json");
		JsonNode body = JSON.readTree(request.body());
		assertThat(body.propertyNames()).containsExactlyInAnyOrder("version", "artifactUri", "sha256");
		assertThat(body.get("version").asString()).isEqualTo("v4");
		assertThat(body.get("artifactUri").asString()).isEqualTo("s3://models/v4/model.txt");
		assertThat(body.get("sha256").asString()).isEqualTo(SHA);
	}

	@Test
	void setActiveModelMapsEachFailure(CapturedOutput output) {
		stub.answer("PUT", "/active-model", 404,
				"{\"title\":\"Not Found\",\"status\":404,\"detail\":\"no file at s3://models/v4/model.txt\"}");
		assertThat(client.setActiveModel("v4", "s3://models/v4/model.txt", SHA))
			.isEqualTo(new Failed(Reason.NOT_FOUND, "no file at s3://models/v4/model.txt"));

		stub.answer("PUT", "/active-model", 422,
				"{\"title\":\"Unprocessable Content\",\"status\":422,\"detail\":\"sha256 mismatch\"}");
		assertThat(client.setActiveModel("v4", "s3://models/v4/model.txt", SHA))
			.isEqualTo(new Failed(Reason.SHA_MISMATCH, "sha256 mismatch"));

		stub.answer("PUT", "/active-model", 500, "{\"title\":\"Internal Server Error\",\"status\":500}");
		assertThat(client.setActiveModel("v4", "s3://models/v4/model.txt", SHA))
			.isEqualTo(new Failed(Reason.ERROR, "Internal Server Error"));

		stub.answer("PUT", "/active-model", 502, "not json");
		assertThat(client.setActiveModel("v4", "s3://models/v4/model.txt", SHA))
			.isEqualTo(new Failed(Reason.ERROR, "HTTP 502"));

		stub.answer("PUT", "/active-model", 200, "{\"version\":\"v4\",\"loadedAt\":\"2026-11-29T10:00:00Z\"}", 3000);
		ActivationOutcome slow = client.setActiveModel("v4", "s3://models/v4/model.txt", SHA);
		assertThat(slow).isInstanceOf(Failed.class);
		assertThat(((Failed) slow).reason()).isEqualTo(Reason.TIMEOUT);

		assertThat(output).doesNotContain(TOKEN);
	}

	@Test
	void setActiveModelOnAClosedPortIsAnError() throws IOException {
		ActivationOutcome outcome = client(closedPortUrl()).setActiveModel("v4", "s3://models/v4/model.txt", SHA);

		assertThat(outcome).isInstanceOf(Failed.class);
		assertThat(((Failed) outcome).reason()).isEqualTo(Reason.ERROR);
	}

	@Test
	void healthReportsTheStatusAndANullActiveModel() {
		stub.answer("GET", "/health", 200, "{\"status\":\"DEGRADED\",\"activeModel\":null}");
		assertThat(client.health()).isEqualTo(new Reported("DEGRADED", null));

		stub.answer("GET", "/health", 200, "{\"status\":\"UP\",\"activeModel\":\"v3\"}");
		assertThat(client.health()).isEqualTo(new Reported("UP", "v3"));
	}

	@Test
	void healthOnAClosedPortIsUnreachable() throws IOException {
		assertThat(client(closedPortUrl()).health()).isInstanceOf(HealthOutcome.Unreachable.class);
	}

	@Test
	void retrainOkIsTrainedAndSendsTheRows() {
		stub.answer("POST", "/retrain", 201, """
				{"version":"v4","algorithm":"LIGHTGBM","artifactUri":"s3://models/v4/model.txt","sha256":"%s",
				"featureSchemaVersion":"v1","metrics":{"prAuc":0.81,"precision":0.7,"recall":0.65,"rows":1200,
				"positives":120,"featureImportance":{"amount_vs_avg_30d":0.6,"is_new_device":0.4}},
				"trainedAt":"2026-11-29T02:00:00Z"}""".formatted(SHA));

		RetrainOutcome outcome = client.retrain(request());

		assertThat(outcome).isInstanceOf(Trained.class);
		TrainedModel model = ((Trained) outcome).model();
		assertThat(model.version()).isEqualTo("v4");
		assertThat(model.sha256()).isEqualTo(SHA);
		assertThat(model.metrics().prAuc()).isEqualTo(0.81);
		assertThat(model.metrics().rocAuc()).isNull();
		assertThat(model.metrics().featureImportance()).containsEntry("amount_vs_avg_30d", 0.6)
			.containsEntry("is_new_device", 0.4);
		ScoringStub.Request request = stub.requests("POST", "/retrain").getFirst();
		assertThat(request.headers().getFirst("X-Service-Token")).isEqualTo(TOKEN);
		JsonNode body = JSON.readTree(request.body());
		assertThat(body.get("version").asString()).isEqualTo("v4");
		assertThat(body.get("trigger").asString()).isEqualTo("MANUAL");
		assertThat(body.get("rows").get(0).get("features").get("amount").asDouble()).isEqualTo(50000.0);
		assertThat(body.get("rows").get(0).get("label").asInt()).isEqualTo(1);
		assertThat(body.has("validationFraction")).isFalse();
	}

	@Test
	void retrainMapsEachFailure() {
		stub.answer("POST", "/retrain", 409, "{\"title\":\"Conflict\",\"status\":409,\"detail\":\"v4 exists\"}");
		assertThat(client.retrain(request())).isEqualTo(new VersionExists("v4 exists"));

		stub.answer("POST", "/retrain", 422,
				"{\"title\":\"Unprocessable Content\",\"status\":422,\"detail\":\"not enough rows\"}");
		assertThat(client.retrain(request())).isEqualTo(new Rejected("not enough rows"));

		stub.answer("POST", "/retrain", 503, "{\"title\":\"Service Unavailable\",\"status\":503}");
		assertThat(client.retrain(request()))
			.isEqualTo(new Unavailable(RetrainOutcome.Reason.ERROR, "Service Unavailable"));

		stub.answer("POST", "/retrain", 201, "{}", 3000);
		RetrainOutcome slow = client.retrain(request());
		assertThat(slow).isInstanceOf(Unavailable.class);
		assertThat(((Unavailable) slow).reason()).isEqualTo(RetrainOutcome.Reason.TIMEOUT);
	}

	private static ScoringModelClient client(String baseUrl) {
		ScoringProperties properties = new ScoringProperties(baseUrl, TOKEN, Duration.ofMillis(150),
				Duration.ofMillis(500),
				new ScoringProperties.Breaker(20, 10, 50, Duration.ofMillis(120), 50, Duration.ofSeconds(10), 3));
		return new ScoringModelClient(properties, SHORT_TIMEOUT, SHORT_TIMEOUT, SHORT_TIMEOUT);
	}

	private static String closedPortUrl() throws IOException {
		try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			return "http://127.0.0.1:" + socket.getLocalPort();
		}
	}

	private static RetrainRequest request() {
		return new RetrainRequest("v4", ModelTrigger.MANUAL, List.of(new TrainingRow(features(), 1)), null, null);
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

}
