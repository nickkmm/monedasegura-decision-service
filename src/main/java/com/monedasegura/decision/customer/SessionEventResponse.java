package com.monedasegura.decision.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

/** The contract's {@code SessionEvent}. */
public record SessionEventResponse(UUID id, UUID customerId, UUID deviceId, SessionEventType eventType,
		@JsonInclude(JsonInclude.Include.NON_NULL) String ipAddress, Instant occurredAt) {

	public static SessionEventResponse from(SessionEvent event) {
		return new SessionEventResponse(event.getId(), event.getCustomer().getId(), event.getDevice().getId(),
				event.getEventType(), event.getIpAddress(), event.getOccurredAt());
	}

}
