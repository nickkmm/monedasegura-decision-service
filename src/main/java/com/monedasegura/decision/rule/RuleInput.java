package com.monedasegura.decision.rule;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The contract's {@code RuleInput}. {@code condition} stays raw JSON so {@link ConditionValidator} can check it. */
public record RuleInput(@NotNull @Pattern(regexp = "^[A-Z][A-Z0-9_]{2,39}$") String code,
		@NotBlank @Size(max = 120) String name, String description, @NotNull Object condition,
		@NotNull RuleAction action) {
}
