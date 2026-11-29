package com.monedasegura.decision.customer;

import com.monedasegura.decision.web.FieldValidationException;
import com.monedasegura.decision.web.IdempotencyKeyReusedException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * The only way a session event is stored: idempotency, customer and device, then one database write. Post-commit
 * work listens to {@link SessionEventCommittedEvent}.
 */
@Service
public class SessionEventService {

	static final String KEY_REUSED = "The Idempotency-Key was already used for a different session event";

	private final SessionEventRepository sessionEvents;

	private final CustomerRepository customers;

	private final DeviceRegistry devices;

	private final SessionEventWriter writer;

	public SessionEventService(SessionEventRepository sessionEvents, CustomerRepository customers,
			DeviceRegistry devices, SessionEventWriter writer) {
		this.sessionEvents = sessionEvents;
		this.customers = customers;
		this.devices = devices;
		this.writer = writer;
	}

	/**
	 * Stores a session event, or returns the stored one when {@code idempotencyKey} was seen.
	 * @throws IdempotencyKeyReusedException if the key was stored for a different session event
	 * @throws FieldValidationException if the customer does not exist
	 */
	public SessionEventSubmission submit(SessionEventInput input, String idempotencyKey) {
		Optional<SessionEventResponse> stored = replay(idempotencyKey, input);
		if (stored.isPresent()) {
			return new SessionEventSubmission(stored.get(), true);
		}
		Customer customer = customers.findById(input.customerId())
			.orElseThrow(() -> new FieldValidationException(List.of(new FieldValidationException.Item("customerId",
					"Customer " + input.customerId() + " not found"))));
		Instant occurredAt = storedInstant((input.occurredAt() != null) ? input.occurredAt() : Instant.now());
		Device device = devices.resolve(input.deviceFingerprint(), null, occurredAt);

		SessionEvent event = new SessionEvent();
		event.setCustomer(customer);
		event.setDevice(device);
		event.setEventType(input.eventType());
		event.setIpAddress(input.ipAddress());
		event.setIdempotencyKey(idempotencyKey);
		event.setOccurredAt(occurredAt);
		try {
			return new SessionEventSubmission(SessionEventResponse.from(writer.write(event)), false);
		}
		catch (DataIntegrityViolationException ex) {
			// A concurrent request with the same key was stored first: answer with its event.
			return replay(idempotencyKey, input).map(response -> new SessionEventSubmission(response, true))
				.orElseThrow(() -> ex);
		}
	}

	/**
	 * The stored event of {@code idempotencyKey}, empty if the key is new.
	 * @throws IdempotencyKeyReusedException if the key was stored for a different session event
	 */
	private Optional<SessionEventResponse> replay(String idempotencyKey, SessionEventInput input) {
		return sessionEvents.findByIdempotencyKey(idempotencyKey).map(stored -> {
			if (!sameEvent(stored, input)) {
				throw new IdempotencyKeyReusedException(KEY_REUSED);
			}
			return SessionEventResponse.from(stored);
		});
	}

	// occurredAt is compared only when the input gives one.
	private static boolean sameEvent(SessionEvent stored, SessionEventInput input) {
		return stored.getCustomer().getId().equals(input.customerId())
				&& stored.getDevice().getFingerprint().equals(input.deviceFingerprint())
				&& stored.getEventType() == input.eventType()
				&& Objects.equals(stored.getIpAddress(), input.ipAddress())
				&& (input.occurredAt() == null || stored.getOccurredAt().equals(storedInstant(input.occurredAt())));
	}

	/** Postgres keeps microseconds, so instants are stored, and compared, at that precision. */
	private static Instant storedInstant(Instant instant) {
		return instant.truncatedTo(ChronoUnit.MICROS);
	}

}
