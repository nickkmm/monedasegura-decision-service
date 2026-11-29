package com.monedasegura.decision.rule;

import java.time.Instant;

/** A backtest of a rule version against the resolved fraud cases; {@code active} is null without an ACTIVE version. */
public record Backtest(Instant runAt, long casesEvaluated, BacktestCounts candidate, BacktestCounts active) {
}
