package com.monedasegura.decision.decision;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Runs {@link DegradedDecisionSweeper#sweep()} every 60 s, only when {@code reevaluation.sweeper.enabled=true}.
 * Tests leave it off and call {@code sweep()} directly.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("reevaluation.sweeper.enabled")
public class DegradedDecisionSweeperScheduling {

	private final DegradedDecisionSweeper sweeper;

	public DegradedDecisionSweeperScheduling(DegradedDecisionSweeper sweeper) {
		this.sweeper = sweeper;
	}

	@Scheduled(fixedDelay = 60, timeUnit = TimeUnit.SECONDS)
	void sweep() {
		sweeper.sweep();
	}

}
