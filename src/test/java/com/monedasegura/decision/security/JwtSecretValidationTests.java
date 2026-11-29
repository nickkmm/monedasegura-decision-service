package com.monedasegura.decision.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class JwtSecretValidationTests {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(JwtConfiguration.class);

	@Test
	void failsWithA31ByteSecret() {
		assertFailsToStart("a".repeat(31));
	}

	@Test
	void failsWithAnEmptySecret() {
		assertFailsToStart("");
	}

	@Test
	void startsWithA32ByteSecret() {
		runner.withPropertyValues("security.jwt.secret=" + "a".repeat(32), "security.jwt.ttl=8h")
			.run(context -> assertThat(context).hasNotFailed().hasSingleBean(JwtDecoder.class));
	}

	private void assertFailsToStart(String secret) {
		runner.withPropertyValues("security.jwt.secret=" + secret, "security.jwt.ttl=8h").run(context -> {
			assertThat(context).hasFailed();
			Throwable root = NestedExceptionUtils.getMostSpecificCause(context.getStartupFailure());
			assertThat(root).hasMessageContaining("JWT_SECRET").hasMessageContaining("32 bytes");
		});
	}

}
