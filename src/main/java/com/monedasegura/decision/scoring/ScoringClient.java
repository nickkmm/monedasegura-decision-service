package com.monedasegura.decision.scoring;

import com.monedasegura.decision.feature.FeatureVector;
import com.monedasegura.decision.scoring.ScoreOutcome.Reason;
import com.monedasegura.decision.scoring.ScoreOutcome.Scored;
import com.monedasegura.decision.scoring.ScoreOutcome.Unavailable;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.SlidingWindowType;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

/**
 * Calls {@code POST /score} of the scoring-service behind a circuit breaker. The HTTP client timeout is the
 * timeout. It never throws: every failure is an {@link Unavailable} and the decision then uses rules only.
 */
public class ScoringClient {

	static final String SERVICE_TOKEN_HEADER = "X-Service-Token";

	private static final Logger log = LoggerFactory.getLogger(ScoringClient.class);

	private final RestClient restClient;

	private final CircuitBreaker circuitBreaker;

	private final ScoringStatus status;

	public ScoringClient(ScoringProperties properties) {
		// HTTP/1.1: the scoring-service does not speak h2c, so skip the upgrade attempt.
		HttpClient httpClient = HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(properties.connectTimeout())
			.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.scoreTimeout());
		this.restClient = RestClient.builder()
			.requestFactory(requestFactory)
			.baseUrl(properties.baseUrl())
			.defaultHeader(SERVICE_TOKEN_HEADER, properties.token())
			.build();
		this.circuitBreaker = CircuitBreaker.of("scoring", breakerConfig(properties.breaker()));
		this.status = new ScoringStatus(circuitBreaker);
	}

	public ScoreOutcome score(UUID transactionId, FeatureVector features) {
		if (!circuitBreaker.tryAcquirePermission()) {
			return new Unavailable(Reason.CIRCUIT_OPEN);
		}
		long start = System.nanoTime();
		try {
			ScoreResponse response = restClient.post()
				.uri("/score")
				.contentType(MediaType.APPLICATION_JSON)
				.body(new ScoreRequest(transactionId, features))
				.retrieve()
				.body(ScoreResponse.class);
			if (response == null) {
				throw new IllegalStateException("The scoring-service answered without a body");
			}
			circuitBreaker.onSuccess(System.nanoTime() - start, TimeUnit.NANOSECONDS);
			return new Scored(response.score(), response.modelVersion(), response.latencyMs());
		}
		catch (HttpClientErrorException ex) {
			// A rejected request (bad payload, wrong token) is our fault, not an outage: it does not trip the breaker.
			circuitBreaker.releasePermission();
			log.error("The scoring-service rejected the score request for transaction {} with status {}",
					transactionId, ex.getStatusCode().value());
			return new Unavailable(Reason.ERROR);
		}
		catch (RuntimeException ex) {
			circuitBreaker.onError(System.nanoTime() - start, TimeUnit.NANOSECONDS, ex);
			Reason reason = reason(ex);
			log.warn("Scoring unavailable for transaction {} ({}): {}", transactionId, reason, ex.getClass().getName());
			return new Unavailable(reason);
		}
	}

	ScoringStatus status() {
		return status;
	}

	private static Reason reason(RuntimeException ex) {
		if (ex instanceof HttpServerErrorException serverError) {
			return serverError.getStatusCode().value() == HttpStatus.SERVICE_UNAVAILABLE.value() ? Reason.NO_MODEL
					: Reason.ERROR;
		}
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			// A connect timeout is a connection error, not a response timeout (and a subclass of it).
			if (cause instanceof HttpConnectTimeoutException) {
				return Reason.ERROR;
			}
			if (cause instanceof HttpTimeoutException) {
				return Reason.TIMEOUT;
			}
		}
		return Reason.ERROR;
	}

	private static CircuitBreakerConfig breakerConfig(ScoringProperties.Breaker breaker) {
		return CircuitBreakerConfig.custom()
			.slidingWindowType(SlidingWindowType.COUNT_BASED)
			.slidingWindowSize(breaker.slidingWindowSize())
			.minimumNumberOfCalls(breaker.minimumNumberOfCalls())
			.failureRateThreshold(breaker.failureRateThreshold())
			.slowCallDurationThreshold(breaker.slowCallDurationThreshold())
			.slowCallRateThreshold(breaker.slowCallRateThreshold())
			.waitDurationInOpenState(breaker.waitDurationInOpenState())
			.permittedNumberOfCallsInHalfOpenState(breaker.permittedNumberOfCallsInHalfOpenState())
			.build();
	}

}
