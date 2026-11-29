package com.monedasegura.decision.decision;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Re-evaluates the degraded ORIGINAL decisions read from the {@code decisions} topic and ignores every other
 * event. Delivery is at least once; {@link ReevaluationService} makes a redelivery harmless.
 */
@Component
public class ReevaluationListener {

	static final String ID = "reevaluation";

	private final ReevaluationService reevaluation;

	public ReevaluationListener(ReevaluationService reevaluation) {
		this.reevaluation = reevaluation;
	}

	@KafkaListener(id = ID, topics = DecisionPublisher.TOPIC, groupId = "decision-service-reevaluator")
	void onDecision(DecisionEvent event) {
		if (event.kind() == DecisionKind.ORIGINAL && event.degraded()) {
			reevaluation.reevaluate(event.decisionId());
		}
	}

}
