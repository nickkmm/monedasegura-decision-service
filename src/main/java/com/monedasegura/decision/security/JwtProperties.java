package com.monedasegura.decision.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("security.jwt")
public record JwtProperties(String secret, Duration ttl) {

	static final int MIN_SECRET_BYTES = 32;

	public JwtProperties {
		if (secret == null || secret.isBlank() || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
			throw new IllegalStateException(
					"JWT_SECRET must be set to a secret of at least " + MIN_SECRET_BYTES + " bytes (UTF-8)");
		}
		if (ttl == null) {
			throw new IllegalStateException("security.jwt.ttl must be set");
		}
	}

}
