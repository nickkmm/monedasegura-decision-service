DECISION: ACCEPT
RISK: medium
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: `POST /rules/{ruleId}/versions/{version}/backtest` runs a DRAFT or SHADOW version against every resolved case and stores TP/FP/FN/TN in `backtest_json`, next to the counts for the rule's ACTIVE version.
- The contract already defines the operation, `Backtest` and `BacktestCounts` (`decision-api.yaml`), and `model.md` §6 describes it. `backtest_json` already exists, so no docs change or migration is needed.
- Both dependencies are merged: the rules API (#14, PR #35, which already makes `submit` require a backtest) and the case queue (#17, PR #39).
- Rated medium risk. It is a permission-gated write, and it unlocks `submit` in the two-step approval flow, but it never changes live verdicts.

## Scope
Build `rule.BacktestService` and the endpoint as the issue specifies:
- `POST /rules/{ruleId}/versions/{version}/backtest` requires `RULE_WRITE`. An unknown rule or version returns 404. A version that is not `DRAFT` or `SHADOW` returns a 409 problem+json.
- Dataset: every `fraud_case` with status `RESOLVED`, joined to its decision's `features_json` and `score`. `CONFIRMED_FRAUD` counts as positive and `DISMISSED` as negative. `OPEN` and `IN_REVIEW` cases are ignored.
- A version "flags" a case when every condition in its `all` list holds, using the same condition logic as `RuleEvaluator`. That means a null score (a degraded decision) or a missing feature never matches. Reuse that logic; don't write a second copy.
- `candidate` holds the counts for the requested version: TP = flags and positive, FP = flags and negative, FN = not flags and positive, TN = not flags and negative.
- `active` holds the same counts for the rule's current ACTIVE version, or null if there is none.
- Store `{runAt, casesEvaluated, candidate, active}` in camelCase, the same shape as the `Backtest` schema, in that version's `backtest_json`, and return it with 200. A second run overwrites the first. `GET .../versions/{version}` returns it in `backtest`.
- Read cases in pages or as a stream, never the whole table in memory. A few thousand cases must finish in seconds.
- Running a backtest does not change the version's status, so `ActiveRuleCache` needs no invalidation.
- Tests cover acceptance criteria 1 to 4. The 403 test uses a user without `RULE_WRITE`. AC 4 goes through the real lifecycle endpoints: create, shadow, add a shadow hit, backtest, then `submit` succeeds.

Left out (as the issue says): backtesting against unlabeled decisions or the Sparkov seed, comparing whole rule sets, and charts.

## Why
The contract (`docs/api/decision-api.yaml`, `/rules/{ruleId}/versions/{version}/backtest`, `Backtest`, `BacktestCounts`) and `docs/model.md` §6 already define this endpoint, and `RuleVersion` already has a `backtest_json` column. `rule/RuleEvaluator.holds` already implements the condition semantics the issue requires, including "a null score never matches". The issue is one endpoint plus one service with clear counting rules, so it fits in one PR.

Note for the spec writer: the main checkout's `develop` predates #35 and #39. Base the work on the up-to-date `origin/develop`, which has the rules API and the case queue.
