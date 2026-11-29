package com.monedasegura.decision.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.scoring.ScoringConfiguration;
import com.monedasegura.decision.scoring.ScoringHealth;
import com.monedasegura.decision.scoring.ScoringModelClient;
import com.monedasegura.decision.scoring.ScoringProperties;
import com.monedasegura.decision.scoring.ScoringStub;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ModelSyncTests {

	private static final ScoringStub stub = new ScoringStub().start();

	@Autowired
	private ModelSync modelSync;

	@Autowired
	private ScoringHealth scoringHealth;

	@Autowired
	private ApplicationContext context;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcTemplate jdbc;

	@DynamicPropertySource
	static void scoringService(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", stub::baseUrl);
	}

	@AfterAll
	static void stopStub() {
		stub.stop();
	}

	@BeforeEach
	void reset() {
		stub.reset();
		jdbc.update("DELETE FROM model_version");
	}

	@Test
	void reSendsTheActiveVersionOnlyWhenTheScoringServiceServesAnother() {
		ModelFixtures fixtures = new ModelFixtures(jdbc);
		fixtures.insert(null, "v1", "SCHEDULED", ModelFixtures.METRICS, "RETIRED", Instant.now().minusSeconds(60));
		fixtures.insert(null, "v2", "SCHEDULED", ModelFixtures.METRICS, "ACTIVE", Instant.now());
		stub.answer("GET", "/health", 200, "{\"status\":\"DEGRADED\",\"activeModel\":null}");
		stub.answer("PUT", "/active-model", 200, "{\"version\":\"v2\",\"loadedAt\":\"2026-11-29T10:00:00Z\"}");

		modelSync.sync();

		assertThat(stub.requests("PUT", "/active-model")).hasSize(1);
		JsonNode sent = json.readTree(stub.requests("PUT", "/active-model").getFirst().body());
		assertThat(sent.get("version").asString()).isEqualTo("v2");
		assertThat(sent.get("artifactUri").asString()).isEqualTo(ModelFixtures.artifactUri("v2"));
		assertThat(sent.get("sha256").asString()).isEqualTo(ModelFixtures.sha256("v2"));
		ScoringHealth.Snapshot degraded = scoringHealth.snapshot();
		assertThat(degraded.status()).isEqualTo("DEGRADED");
		assertThat(degraded.activeModel()).isNull();
		assertThat(degraded.checkedAt()).isNotNull();

		stub.answer("GET", "/health", 200, "{\"status\":\"UP\",\"activeModel\":\"v2\"}");
		modelSync.sync();

		assertThat(stub.requests("PUT", "/active-model")).hasSize(1);
		assertThat(scoringHealth.snapshot().status()).isEqualTo("UP");
		assertThat(scoringHealth.snapshot().activeModel()).isEqualTo("v2");
	}

	@Test
	void sendsNothingWithoutAnActiveRow() {
		stub.answer("GET", "/health", 200, "{\"status\":\"DEGRADED\",\"activeModel\":null}");

		modelSync.sync();

		assertThat(stub.requests("GET", "/health")).hasSize(1);
		assertThat(stub.requests("PUT", "/active-model")).isEmpty();
	}

	@Test
	void anUnreachableScoringServiceIsRecordedAndDoesNotThrow() {
		ScoringStub stopped = new ScoringStub().start();
		String baseUrl = stopped.baseUrl();
		stopped.stop();
		ModelVersionRepository models = mock(ModelVersionRepository.class);
		ScoringHealth health = new ScoringHealth();
		ScoringProperties properties = new ScoringProperties(baseUrl, "", Duration.ofMillis(150),
				Duration.ofMillis(500), null);
		ModelSync sync = new ModelSync(new ScoringModelClient(properties), health, models);

		assertThatNoException().isThrownBy(sync::sync);

		assertThat(health.snapshot().status()).isEqualTo(ScoringHealth.UNREACHABLE);
		assertThat(health.snapshot().activeModel()).isNull();
		assertThat(health.snapshot().checkedAt()).isNotNull();
		verify(models, never()).findFirstByStatusOrderByTrainedAtDesc(ModelStatus.ACTIVE);
	}

	@Test
	void theDefaultTestConfigurationHasNoScheduledSync() {
		assertThat(context.getBeansOfType(ModelSyncScheduling.class)).isEmpty();
		assertThat(context.getBeansOfType(ModelSync.class)).hasSize(1);
		assertThat(context.getBeansOfType(ScoringHealth.class)).hasSize(1);
	}

	// Nothing here calls sync(): the scheduled trigger must ask /health on its own.
	@Test
	void whenEnabledTheSyncRunsAtStartup() {
		ScoringStub startup = new ScoringStub().start();
		try {
			startup.answer("GET", "/health", 200, "{\"status\":\"UP\",\"activeModel\":null}");
			startup.awaitReady();
			new ApplicationContextRunner()
				.withUserConfiguration(ScoringConfiguration.class, ModelSync.class, ModelSyncScheduling.class)
				.withBean(ModelVersionRepository.class, () -> mock(ModelVersionRepository.class))
				.withPropertyValues(scoringProperties(startup.baseUrl()))
				.withPropertyValues("scoring.model-sync.enabled=true")
				.run(enabled -> {
					assertThat(enabled).hasSingleBean(ModelSyncScheduling.class);
					ScoringHealth health = enabled.getBean(ScoringHealth.class);
					// The stub sees the request before sync() stores the answer: wait for the stored snapshot.
					long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
					while (health.snapshot().checkedAt() == null && System.nanoTime() < deadline) {
						Thread.sleep(20);
					}
					assertThat(startup.requests("GET", "/health")).isNotEmpty();
					assertThat(health.snapshot().checkedAt()).isNotNull();
					assertThat(health.snapshot().status()).isEqualTo("UP");
				});
		}
		finally {
			startup.stop();
		}
	}

	private static String[] scoringProperties(String baseUrl) {
		return new String[] { "scoring.base-url=" + baseUrl, "scoring.token=" + UUID.randomUUID(),
				"scoring.score-timeout=150ms", "scoring.connect-timeout=2s",
				"scoring.breaker.sliding-window-size=20", "scoring.breaker.minimum-number-of-calls=10",
				"scoring.breaker.failure-rate-threshold=50", "scoring.breaker.slow-call-duration-threshold=120ms",
				"scoring.breaker.slow-call-rate-threshold=50", "scoring.breaker.wait-duration-in-open-state=10s",
				"scoring.breaker.permitted-number-of-calls-in-half-open-state=3" };
	}

}
