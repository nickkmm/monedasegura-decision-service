package com.monedasegura.decision.decision;

import com.monedasegura.decision.model.ModelVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publishes every committed decision, ORIGINAL or REEVALUATION, to the {@code decisions} topic. It runs on the task
 * executor, not on the request thread, so a slow or dead broker never delays {@code POST /transactions}; a failed
 * send is logged and dropped.
 */
@Component
public class DecisionPublisher {

	static final String TOPIC = "decisions";

	private static final Logger log = LoggerFactory.getLogger(DecisionPublisher.class);

	private final DecisionRepository decisions;

	private final KafkaTemplate<String, DecisionEvent> kafka;

	public DecisionPublisher(DecisionRepository decisions, KafkaTemplate<String, DecisionEvent> kafka) {
		this.decisions = decisions;
		this.kafka = kafka;
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void publish(DecisionCommittedEvent committed) {
		try {
			Decision decision = decisions.findWithTransactionAndModelById(committed.decisionId()).orElse(null);
			if (decision == null) {
				log.warn("Decision {} was not found: it is not published", committed.decisionId());
				return;
			}
			DecisionEvent event = event(decision);
			kafka.send(TOPIC, event.transactionId().toString(), event).whenComplete((result, ex) -> {
				if (ex != null) {
					log.warn("Publishing decision {} failed: {}", committed.decisionId(), ex.toString());
				}
			});
		}
		catch (RuntimeException ex) {
			log.warn("Publishing decision {} failed: {}", committed.decisionId(), ex.toString());
		}
	}

	private static DecisionEvent event(Decision decision) {
		ModelVersion model = decision.getModelVersion();
		return new DecisionEvent(decision.getId(), decision.getTransaction().getId(), decision.getKind(),
				decision.getVerdict(), (decision.getScore() != null) ? decision.getScore().doubleValue() : null,
				decision.isDegraded(), (model != null) ? model.getVersion() : null, decision.getDecidedAt());
	}

}
