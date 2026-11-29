package com.monedasegura.decision.scoring;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ScoringProperties.class)
public class ScoringConfiguration {

	@Bean
	ScoringClient scoringClient(ScoringProperties properties) {
		return new ScoringClient(properties);
	}

	// Shares the client's circuit breaker.
	@Bean
	ScoringStatus scoringStatus(ScoringClient scoringClient) {
		return scoringClient.status();
	}

	@Bean
	ScoringModelClient scoringModelClient(ScoringProperties properties) {
		return new ScoringModelClient(properties);
	}

	@Bean
	ScoringHealth scoringHealth() {
		return new ScoringHealth();
	}

}
