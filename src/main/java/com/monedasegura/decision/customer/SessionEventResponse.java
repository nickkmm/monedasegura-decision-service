package com.monedasegura.decision.customer;

import java.time.Instant;
import java.util.UUID;

/** The contract's {@code SessionEvent}. */
public record SessionEventResponse(UUID id, UUID customerId, UUID deviceId, SessionEventType eventType,
		String ipAddress, Instant occurredAt) {

	public static SessionEventResponse from(SessionEvent event) {
		return new SessionEventResponse(event.getId(), event.getCustomer().getId(), event.getDevice().getId(),
				event.getEventType(), event.getIpAddress(), event.getOccurredAt());
	}

}
