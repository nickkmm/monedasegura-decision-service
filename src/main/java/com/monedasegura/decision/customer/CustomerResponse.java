package com.monedasegura.decision.customer;

import java.time.Instant;
import java.util.UUID;

/** The contract's {@code Customer}: personal data masked. Build it only with {@link CustomerMasker}. */
public record CustomerResponse(UUID id, String maskedName, String maskedDocument, String homeCity,
		Instant createdAt) {
}
