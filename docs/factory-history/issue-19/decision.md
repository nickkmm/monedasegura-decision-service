ESCALATE

## Summary
- Adds `POST /rules/{ruleId}/versions/{version}/backtest` (`RULE_WRITE`), backed by a new `rule.BacktestService`. It runs a DRAFT or SHADOW version against the RESOLVED, labeled cases and returns the TP/FP/FN/TN counts, next to the counts for the ACTIVE version.
- The result goes into the existing `rule_version.backtest_json`, so `submit` now works through HTTP alone. There is no migration, no new dependency, and no contract or config change.
- `RuleEvaluator` now matches on a feature map, so the operator logic still exists in only one place. Cases are read in keyset pages of 500, and the rule row stays locked for the whole run.
- The gate passed: 225 tests, 0 failures. Both reviews are PASS with no findings. Every acceptance criterion is met.
- Recommendation: merge. A person always merges in this project; the one thing to look at is a small AGENTS.md edit.

## Why
The change does what the contract (`decision-api.yaml` `runBacktest`, `Backtest`, `BacktestCounts`) and `model.md` §6 describe. It stays inside intake's Scope, and it uses the existing `RULE_WRITE` permission rather than changing any permission, JWT or approval rule. The only real concern is an edit to `AGENTS.md` inside the `factory:start` block. That block is marked "managed by monedasegura-infra factory/bin/install; edit it there", so a reinstall would erase the new sentence.

## Acceptance criteria
1. Counts: met. I checked this one by hand in `BacktestTests.countsTheCandidateNextToTheActiveVersionAndStoresTheResult`. v2 (`tx_count_1h >= 5`) flags cases A (confirmed) and C (dismissed), which gives 1/1/1/1. v1 (`amount >= 100000`) flags only A, which gives TP1 FP0 FN1 TN2. The test asserts exactly those numbers. v1 becomes ACTIVE through the real lifecycle, approved by a second RISK_LEAD.
2. Stored: met. In the same test, the `backtest` from GET equals the POST body, and `jsonb_object_keys` returns exactly runAt, casesEvaluated, candidate and active.
3. No active version: met. `active` is present and null, the raw body contains `"active":null`, and the stored copy is null too.
4. Ignored cases: met. With OPEN, IN_REVIEW and RESOLVED-with-null-label cases also present, `casesEvaluated` is 2. The SQL filters on `status = 'RESOLVED' AND label IN (...)`.
5. Null score: met. With `score >= 0.5`, the two null-score cases count as FN and TN.
6. 409: met. Backtests on an ACTIVE version and on a PENDING_APPROVAL version return problem+json, and `backtest_json` is unchanged afterwards.
7. 403: met. An ANALYST user gets 403, and the endpoint has `@PreAuthorize("hasAuthority('RULE_WRITE')")`.
8. 404: met. The test checks both "Rule not found" and "Rule version not found", using the messages shared with `RuleService`.
9. Submit after backtest: met. The test goes create, shadow, SQL shadow hit, HTTP backtest, then submit, which returns `PENDING_APPROVAL`. No `backtest_json` is set with SQL.
10. Paging: met. 1007 cases (2 x PAGE_SIZE + 7) are all counted. The do/while loop keeps fetching while a page comes back full.
11. Single matching logic: met. The diff only adds `matches` and a map-based `holds` in `RuleEvaluator`, and `BacktestService` calls `RuleEvaluator.matches`.
12. Docs: met. The "Rules." bullet in `AGENTS.md` names `rule.BacktestService`. See the note below.

## For the human
Recommendation: merge

Nothing here falls under this project's "don't merge yet" checks:
- The endpoint, status codes and field names match `decision-api.yaml`.
- There is no migration, environment variable or `docker-compose.yml` change.
- It uses the permission named in the contract's `x-required-permission` and does not change JWT, permissions, the scoring token or the simulator rule.
- Backtesting does not change any status or the approver check. It only fills the `backtest_json` that `submit` already required.

One thing to check before you merge:
- **AGENTS.md managed block.** The new sentence in the "Rules." bullet sits between `<!-- factory:start (managed by monedasegura-infra factory/bin/install; edit it there) -->` and `<!-- factory:end -->`. The spec asked for this edit, but the next `factory/bin/install` run from monedasegura-infra will overwrite it. Either copy the sentence into the monedasegura-infra source of that block, or accept that it is temporary. The same block already holds other repo-specific bullets, so this is not new.

Optional, for later (from the security review notes, not blocking): each run scans every resolved case while holding the rule row lock. That is fine for the MVP; add a timeout or rate limit if the case table grows large.

Files to look at:
- `src/main/java/com/monedasegura/decision/rule/BacktestService.java`
- `src/main/java/com/monedasegura/decision/rule/RuleEvaluator.java` (the refactor to `matches` and `holds(Map)`)
- `src/main/java/com/monedasegura/decision/rule/RuleController.java`
- `src/test/java/com/monedasegura/decision/rule/BacktestTests.java`
- `AGENTS.md` (line 96, inside the managed block)
