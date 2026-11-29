package com.monedasegura.decision.scoring;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where and how to call the scoring-service. The token comes only from {@code SCORING_SERVICE_TOKEN} and is never
 * printed: {@link #toString()} masks it.
 */
@ConfigurationProperties("scoring")
public record ScoringProperties(String baseUrl, String token, Duration scoreTimeout, Duration connectTimeout,
		Breaker breaker) {

	public ScoringProperties {
		if (token == null) {
			token = "";
		}
	}

	@Override
	public String toString() {
		return "ScoringProperties[baseUrl=" + baseUrl + ", token=****, scoreTimeout=" + scoreTimeout
				+ ", connectTimeout=" + connectTimeout + ", breaker=" + breaker + "]";
	}

	/**
	 * The circuit breaker settings, named after Resilience4j's {@code CircuitBreakerConfig}.
	 */
	public record Breaker(int slidingWindowSize, int minimumNumberOfCalls, float failureRateThreshold,
			Duration slowCallDurationThreshold, float slowCallRateThreshold, Duration waitDurationInOpenState,
			int permittedNumberOfCallsInHalfOpenState) {

	}

}
