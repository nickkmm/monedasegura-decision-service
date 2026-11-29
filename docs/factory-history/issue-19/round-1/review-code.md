VERDICT: PASS

## Summary
- Adds POST /rules/{ruleId}/versions/{version}/backtest (RULE_WRITE) backed by a new BacktestService that locks the rule row, pages resolved labeled cases by id (500 per page) and tallies TP/FP/FN/TN for the candidate and the ACTIVE version in one pass.
- RuleEvaluator gets a Map-based holds core and a matches helper; the operator switch exists only in RuleEvaluator.
- The result is stored in backtest_json through the JsonMapper, so submit is unlocked and GET returns the same value. Status errors give 409 and not-found gives 404 with the existing messages.
- AGENTS.md is updated and BacktestTests is added. No migration or contract change.

## Findings
None.

## Notes
- If runAt is later compared as exact strings, Instant.now() precision could matter. It is serialized once and stored as-is, so POST and GET match.
