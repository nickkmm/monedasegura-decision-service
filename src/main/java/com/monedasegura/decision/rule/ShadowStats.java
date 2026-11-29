package com.monedasegura.decision.rule;

import java.time.Instant;

/** The contract's {@code ShadowStats}: what a version did on live traffic while it ran in shadow. */
public record ShadowStats(Instant since, long evaluated, long matched, long verdictChanges) {
}
