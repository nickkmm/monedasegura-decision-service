package com.monedasegura.decision.customer;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Step 1 of the write order (features.md): the {@code session_event} row. The event it publishes reaches
 * {@code AFTER_COMMIT} listeners only if the insert commits.
 */
@Component
public class SessionEventWriter {

	private final SessionEventRepository sessionEvents;

	private final ApplicationEventPublisher events;

	public SessionEventWriter(SessionEventRepository sessionEvents, ApplicationEventPublisher events) {
		this.sessionEvents = sessionEvents;
		this.events = events;
	}

	@Transactional
	public SessionEvent write(SessionEvent event) {
		SessionEvent stored = sessionEvents.saveAndFlush(event);
		events.publishEvent(new SessionEventCommittedEvent(stored.getId(), stored.getCustomer().getId(),
				stored.getEventType(), stored.getOccurredAt()));
		return stored;
	}

}
