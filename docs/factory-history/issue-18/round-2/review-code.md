VERDICT: PASS

## Summary
- Decisions are published to `decisions` after commit through an `@Async` AFTER_COMMIT listener. Send failures are logged at WARN and never reach the caller.
- `ReevaluationService` scores outside any DB transaction. `DecisionWriter.writeReevaluation` locks the original row and re-checks for an existing REEVALUATION, so redelivery and listener/sweeper races store at most one. A case opens only if the transaction has none.
- The listener and the sweeper match the spec: the sweeper is gated on `ScoringHealth`, runs every 60 s and logs a per-decision failure without stopping the batch.
- Config, test Kafka container, test-side topic creation, off-by-default test properties and the AGENTS.md bullet are in place. There is no production `NewTopic`. Checks passed in round 2.
- There was no round-1 review file, so this was reviewed fresh. The one extra commit, a shared Kafka test broker, is a reasonable test-only change.

## Findings
None.

## Notes
- `ReevaluationService` checks `existsByTransactionIdAndKind` and `DecisionWriter` repeats it under the lock. The first check is a cheap pre-filter and the second is the real guard, so this is fine.
