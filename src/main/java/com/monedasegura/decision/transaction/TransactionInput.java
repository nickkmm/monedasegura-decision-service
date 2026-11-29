package com.monedasegura.decision.transaction;

import com.monedasegura.decision.customer.DeviceOs;
import com.monedasegura.decision.decision.TransactionCommand;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The contract's {@code TransactionInput}. The amount is a whole number of COP that fits numeric(14,2). */
public record TransactionInput(@NotNull UUID customerId, @NotBlank @Size(max = 64) String deviceFingerprint,
		DeviceOs deviceOs, @NotNull TransactionType type, @Size(max = 30) String category,
		@NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 0) BigDecimal amount,
		@Pattern(regexp = "COP") String currency, @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
		@NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude, @Size(max = 120) String counterparty,
		Instant occurredAt) {

	public TransactionCommand toCommand(TransactionSource source, Scenario scenario) {
		return new TransactionCommand(customerId, deviceFingerprint, deviceOs, type, category, amount, currency,
				latitude, longitude, counterparty, occurredAt, source, scenario);
	}

}
