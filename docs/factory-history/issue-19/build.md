STATUS: READY

# Build: Backtest a rule version against resolved cases

## Summary
- Adds `POST /rules/{ruleId}/versions/{version}/backtest` (`RULE_WRITE`). It runs a DRAFT or SHADOW version against the RESOLVED, labeled cases and returns TP/FP/FN/TN, next to the counts for the ACTIVE version (`active: null` when there is none).
- The result is stored in `rule_version.backtest_json`, so `submit` works through HTTP alone.
- The rule row is locked for the whole run, and cases are read in keyset pages of 500 (`BacktestService.PAGE_SIZE`).
- Matching reuses `RuleEvaluator.matches` / `holds`, which now work on a feature map. There is still only one operator switch.
- New `BacktestTests` (6 tests) cover all the acceptance criteria. The full `./mvnw -B verify` passes (225 tests).

## Changes
- `rule/RuleEvaluator.java`: the core `holds(Condition, Map<String,Object>, Double)` takes a feature map. The `FeatureVector` overload delegates with `asMap()`, so `RuleEvaluatorTests` is unchanged. New package-visible `matches(ConditionSet, Map, Double)` is used by `evaluate` and by `BacktestService`.
- `rule/Backtest.java`, `rule/BacktestCounts.java`: new records with the contract's field names.
- `rule/BacktestService.java`: new. `@Transactional run`:
  - locks the rule with `findForUpdate`, loads the version, and returns 409 unless the version is DRAFT or SHADOW;
  - loads the ACTIVE version, if any;
  - pages over `fraud_case JOIN decision` (RESOLVED, label in CONFIRMED_FRAUD/DISMISSED) ordered by id, `LIMIT 500`, and tallies each page;
  - converts the record to a Map with `JsonMapper` and sets it as `backtestJson`.
  - It doesn't change status and doesn't invalidate the cache.
- `rule/RuleController.java`: the new endpoint, delegating to `BacktestService`.
- `rule/RuleService.java`: `ruleNotFound()` / `versionNotFound()` are now package-private, so the 404 messages are shared.
- `src/test/java/.../rule/BacktestTests.java`: new tests. Each test starts and ends with no `fraud_case` rows. Afterwards it deletes its hits, decisions, transactions, customers, rule versions and rules, then invalidates the cache.
- `AGENTS.md`: one sentence about `rule.BacktestService` added to the "Rules." bullet. That bullet sits inside the `factory:start` block, which a marker says is managed by monedasegura-infra `factory/bin/install`. The spec required the edit, but a future install could overwrite it.

## Acceptance criteria
1. [x] Counts: `countsTheCandidateNextToTheActiveVersionAndStoresTheResult`.
   - v1 (`amount >= 100000`) becomes ACTIVE through create, shadow, shadow hit, backtest, submit and approval by a second RISK_LEAD. v2 (`tx_count_1h >= 5`) is DRAFT.
   - With 4 resolved cases (2 confirmed, 2 dismissed), the result is `casesEvaluated` 4, candidate 1/1/1/1 and active TP1 FP0 FN1 TN2, asserted explicitly.
   - `./mvnw -B verify -Dtest=BacktestTests,RuleEvaluatorTests`: 6 + 34 tests, 0 failures.
2. [x] Stored: in the same test, `GET .../versions/2` `backtest` equals the POST body (JsonNode equality). `jsonb_object_keys(backtest_json)` gives exactly runAt, casesEvaluated, candidate and active.
3. [x] No active version: `withoutAnActiveVersionActiveIsNullAndOnlyResolvedCasesCount`.
   - `active` is present and null.
   - The raw body contains `"active":null`.
   - The stored backtest also has `active: null`.
4. [x] Ignored cases: in the same test, OPEN, IN_REVIEW and RESOLVED-with-null-label cases are present, and `casesEvaluated` is 2.
5. [x] Null score: `aNullScoreNeverMatchesAScoreCondition`. With `score >= 0.5`, a confirmed case with score 0.9 and two null-score cases (one confirmed, one dismissed) give TP1 FP0 FN1 TN1.
6. [x] 409:
   - ACTIVE version (in test 1) and PENDING_APPROVAL version (`aBacktestLetsAShadowVersionBeSubmittedAndPendingVersionsAreRefused`) both return 409 `application/problem+json`.
   - `backtest_json::text` is unchanged before and after.
7. [x] 403: an ANALYST user gets 403 problem+json, and `backtest_json` stays null (`refusesCallersWithoutRuleWriteAndUnknownRulesOrVersions`).
8. [x] 404: an unknown ruleId returns 404 "Rule not found", and version 99 of an existing rule returns 404 "Rule version not found" (same test).
9. [x] Submit after backtest: create, shadow, one shadow hit by SQL, POST backtest, then submit returns 200 `PENDING_APPROVAL`. No `backtest_json` is set by SQL.
10. [x] Paging: `readsTheCasesInPages` inserts `2 * PAGE_SIZE + 7` (1007) resolved cases with one set-based SQL statement. `casesEvaluated` = 1007, and TP/FP/FN/TN match the split computed in Java.
11. [x] Single matching logic: `grep -rn "case Operators" src/main/java` lists only lines 62-68 of `RuleEvaluator.java`. `RuleEvaluatorTests` passes unchanged (34 tests).
12. [x] Docs: the "Rules." bullet of `AGENTS.md` now mentions `rule.BacktestService`.

## Validation
- `./mvnw -B verify -Dtest=BacktestTests,RuleEvaluatorTests -Dsurefire.failIfNoSpecifiedTests=false`: passed (6 + 34 tests).
- `bash factory/checks.sh` (`./mvnw -B verify`): passed, BUILD SUCCESS, 225 tests, 0 failures, 0 errors.
- `grep -rn "case Operators" src/main/java`: matches only in `RuleEvaluator.java`.
- No changes under `db/migration`, `factory/checks.sh` or `factory/config.json`.

## Log
### Round 1
- Implemented the spec:
  - refactored `RuleEvaluator`;
  - added the `Backtest` / `BacktestCounts` records, `BacktestService` and the controller endpoint;
  - made the RuleService 404 factories package-private;
  - added `BacktestTests`;
  - updated `AGENTS.md`.
- Ran the gate: green.
- Three commits pushed to `factory/014-add-rule-version-backtests`, and draft PR #41 opened against develop.
- Note: the `AGENTS.md` bullet I edited is inside the `factory:start` managed block (generated by monedasegura-infra `factory/bin/install`). The edit may need to be mirrored there to survive a reinstall.
