package com.monedasegura.decision.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ScoringHealthTests {

	private static final Instant T0 = Instant.parse("2026-11-29T08:00:00Z");

	@Test
	void beforeTheFirstCheckEveryValueIsNull() {
		ScoringHealth.Snapshot snapshot = new ScoringHealth().snapshot();

		assertThat(snapshot.checkedAt()).isNull();
		assertThat(snapshot.noActiveModelSince()).isNull();
	}

	@Test
	void keepsTheFirstCheckWithNoModelUntilAModelIsReported() {
		ScoringHealth health = new ScoringHealth();

		health.record(ScoringHealth.UNREACHABLE, null, T0);
		health.record("DEGRADED", null, T0.plusSeconds(30));
		health.record(ScoringHealth.UNREACHABLE, null, T0.plusSeconds(60));

		assertThat(health.snapshot().checkedAt()).isEqualTo(T0.plusSeconds(60));
		assertThat(health.snapshot().noActiveModelSince()).isEqualTo(T0);

		health.record("UP", "v2", T0.plusSeconds(90));

		assertThat(health.snapshot().activeModel()).isEqualTo("v2");
		assertThat(health.snapshot().noActiveModelSince()).isNull();

		health.record("DEGRADED", null, T0.plusSeconds(120));

		assertThat(health.snapshot().noActiveModelSince()).isEqualTo(T0.plusSeconds(120));
	}

}
