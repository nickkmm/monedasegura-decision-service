package com.monedasegura.decision.rule;

import jakarta.validation.constraints.NotNull;

/** The contract's {@code RuleVersionInput}. {@code condition} stays raw JSON so {@link ConditionValidator} can check it. */
public record RuleVersionInput(@NotNull Object condition, @NotNull RuleAction action) {
}
