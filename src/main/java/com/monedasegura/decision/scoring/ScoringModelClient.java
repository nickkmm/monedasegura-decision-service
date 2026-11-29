package com.monedasegura.decision.scoring;

import com.monedasegura.decision.scoring.ActivationOutcome.Failed;
import com.monedasegura.decision.scoring.ActivationOutcome.Loaded;
import com.monedasegura.decision.scoring.HealthOutcome.Reported;
import com.monedasegura.decision.scoring.HealthOutcome.Unreachable;
import com.monedasegura.decision.scoring.RetrainOutcome.Rejected;
import com.monedasegura.decision.scoring.RetrainOutcome.Trained;
import com.monedasegura.decision.scoring.RetrainOutcome.VersionExists;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Calls the model endpoints of the scoring-service: {@code GET /health}, {@code PUT /active-model} and
 * {@code POST /retrain}. These are admin and sync calls, so they skip the {@code /score} circuit breaker. It never
 * throws: every method returns a typed result.
 */
public class ScoringModelClient {

	private static final Duration HEALTH_TIMEOUT = Duration.ofSeconds(5);

	private static final Duration ACTIVATE_TIMEOUT = Duration.ofSeconds(30);

	private static final Duration RETRAIN_TIMEOUT = Duration.ofSeconds(120);

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final RestClient healthClient;

	private final RestClient activateClient;

	private final RestClient retrainClient;

	public ScoringModelClient(ScoringProperties properties) {
		this(properties, HEALTH_TIMEOUT, ACTIVATE_TIMEOUT, RETRAIN_TIMEOUT);
	}

	ScoringModelClient(ScoringProperties properties, Duration healthTimeout, Duration activateTimeout,
			Duration retrainTimeout) {
		// HTTP/1.1: the scoring-service does not speak h2c, so skip the upgrade attempt.
		HttpClient httpClient = HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(properties.connectTimeout())
			.build();
		this.healthClient = restClient(properties, httpClient, healthTimeout);
		this.activateClient = restClient(properties, httpClient, activateTimeout);
		this.retrainClient = restClient(properties, httpClient, retrainTimeout);
	}

	public HealthOutcome health() {
		try {
			HealthBody body = healthClient.get().uri("/health").retrieve().body(HealthBody.class);
			if (body == null || body.status() == null) {
				return new Unreachable("The scoring-service answered /health without a status");
			}
			return new Reported(body.status(), body.activeModel());
		}
		catch (RestClientResponseException ex) {
			return new Unreachable(detail(ex));
		}
		catch (RuntimeException ex) {
			return new Unreachable(failureDetail(ex));
		}
	}

	public ActivationOutcome setActiveModel(String version, String artifactUri, String sha256) {
		try {
			ActiveModelBody body = activateClient.put()
				.uri("/active-model")
				.contentType(MediaType.APPLICATION_JSON)
				.body(new ActiveModelRequest(version, artifactUri, sha256))
				.retrieve()
				.body(ActiveModelBody.class);
			if (body == null || body.version() == null) {
				return new Failed(ActivationOutcome.Reason.ERROR,
						"The scoring-service answered /active-model without a version");
			}
			return new Loaded(body.version());
		}
		catch (RestClientResponseException ex) {
			ActivationOutcome.Reason reason = switch (ex.getStatusCode().value()) {
				case 404 -> ActivationOutcome.Reason.NOT_FOUND;
				case 422 -> ActivationOutcome.Reason.SHA_MISMATCH;
				default -> ActivationOutcome.Reason.ERROR;
			};
			return new Failed(reason, detail(ex));
		}
		catch (RuntimeException ex) {
			ActivationOutcome.Reason reason = isTimeout(ex) ? ActivationOutcome.Reason.TIMEOUT
					: ActivationOutcome.Reason.ERROR;
			return new Failed(reason, failureDetail(ex));
		}
	}

	public RetrainOutcome retrain(RetrainRequest request) {
		try {
			TrainedModel model = retrainClient.post()
				.uri("/retrain")
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.retrieve()
				.body(TrainedModel.class);
			if (model == null) {
				return new RetrainOutcome.Unavailable(RetrainOutcome.Reason.ERROR,
						"The scoring-service answered /retrain without a body");
			}
			return new Trained(model);
		}
		catch (RestClientResponseException ex) {
			return switch (ex.getStatusCode().value()) {
				case 409 -> new VersionExists(detail(ex));
				case 422 -> new Rejected(detail(ex));
				default -> new RetrainOutcome.Unavailable(RetrainOutcome.Reason.ERROR, detail(ex));
			};
		}
		catch (RuntimeException ex) {
			RetrainOutcome.Reason reason = isTimeout(ex) ? RetrainOutcome.Reason.TIMEOUT : RetrainOutcome.Reason.ERROR;
			return new RetrainOutcome.Unavailable(reason, failureDetail(ex));
		}
	}

	private static RestClient restClient(ScoringProperties properties, HttpClient httpClient, Duration readTimeout) {
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(readTimeout);
		return RestClient.builder()
			.requestFactory(requestFactory)
			.baseUrl(properties.baseUrl())
			.defaultHeader(ScoringClient.SERVICE_TOKEN_HEADER, properties.token())
			.build();
	}

	// The problem's detail, else its title, else the HTTP status.
	private static String detail(RestClientResponseException ex) {
		try {
			JsonNode problem = JSON.readTree(ex.getResponseBodyAsString());
			for (String field : new String[] { "detail", "title" }) {
				JsonNode value = problem.get(field);
				if (value != null && value.isString() && !value.asString().isBlank()) {
					return value.asString();
				}
			}
		}
		catch (RuntimeException ignored) {
			// Not a problem body: fall back to the status.
		}
		return "HTTP " + ex.getStatusCode().value();
	}

	// Only the exception type: messages can carry URLs, never needed here.
	private static String failureDetail(RuntimeException ex) {
		if (isTimeout(ex)) {
			return "The scoring-service did not answer in time";
		}
		return "The scoring-service is unreachable (" + ex.getClass().getSimpleName() + ")";
	}

	private static boolean isTimeout(RuntimeException ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			// A connect timeout is a connection error, not a response timeout (and a subclass of it).
			if (cause instanceof HttpConnectTimeoutException) {
				return false;
			}
			if (cause instanceof HttpTimeoutException) {
				return true;
			}
		}
		return false;
	}

	private record HealthBody(String status, String activeModel) {

	}

	private record ActiveModelRequest(String version, String artifactUri, String sha256) {

	}

	private record ActiveModelBody(String version) {

	}

}
