package com.monedasegura.decision.customer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** The contract's {@code SessionEventInput}. {@code ipAddress} is a dotted-quad IPv4 address: no IPv6, no CIDR. */
public record SessionEventInput(@NotNull UUID customerId, @NotBlank @Size(max = 64) String deviceFingerprint,
		@NotNull SessionEventType eventType,
		@Pattern(regexp = "((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)",
				message = "must be an IPv4 address") String ipAddress,
		Instant occurredAt) {

}
