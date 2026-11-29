# Backtest a rule version against resolved cases

> Issue #19: Add rule version backtests against labeled cases

## Summary
- Adds `POST /api/v1/rules/{ruleId}/versions/{version}/backtest` (`RULE_WRITE`). It runs a `DRAFT` or `SHADOW` version against every `RESOLVED` fraud case and returns TP/FP/FN/TN, next to the same counts for the rule's `ACTIVE` version.
- The result is stored in `rule_version.backtest_json`, which already exists. That unlocks `submit`, which already refuses a version without a backtest. No migration and no contract change are needed.
- Matching reuses `RuleEvaluator.holds`. It gets a small refactor so it can read a stored `features_json` map, which means there is still only one copy of the condition logic.
- Cases are read in pages, never the whole table at once. The rule row is locked for the run so a concurrent edit can't leave a stale backtest.
- New `BacktestTests` cover the issue's four acceptance criteria, paging and 404.

## Context
- **Contract**: `<main checkout>/../monedasegura-infra/docs/api/decision-api.yaml`:
  - `/rules/{ruleId}/versions/{version}/backtest` (`runBacktest`): 200 `Backtest`, plus 401/403/404/409, `x-required-permission: RULE_WRITE`, "Allowed in `DRAFT` and `SHADOW`".
  - `Backtest`: `runAt` (date-time), `casesEvaluated` (int ≥ 0), `candidate` (`BacktestCounts`), `active` (`BacktestCounts` or null).
  - `BacktestCounts`: `truePositives`, `falsePositives`, `falseNegatives`, `trueNegatives`.
  - `RuleVersion.backtest`: `Backtest` or null.
- **Model**: `model.md` §6 says submit needs shadow hits **and** `backtest_json`, and describes Backtest. §5.4 says a null score never matches score rules. The `RULE_WRITE` permission includes "run backtests".
- **Rule package** (`src/main/java/com/monedasegura/decision/rule/`):
  - `RuleController`: the existing lifecycle endpoints, each with `@PreAuthorize("hasAuthority(...)")`.
  - `RuleService`:
    - `locked(ruleId, n)` locks the rule row through `RuleRepository.findForUpdate`, then loads the version. It throws `NotFoundException("Rule not found")` or `NotFoundException("Rule version not found")`.
    - `requireStatus` throws `ConflictException`.
    - `update()` clears `backtestJson`.
    - `submit()` throws 409 when `getBacktestJson() == null`.
    - `describe()` already returns `version.getBacktestJson()` as `backtest`.
  - `RuleVersion.backtestJson` is a `Map<String, Object>` mapped to jsonb (`@JdbcTypeCode(SqlTypes.JSON)`).
  - `RuleVersionRepository`:
    - `findWithUsersByRuleIdAndVersion` loads one version.
    - `findByRuleIdAndStatus(ruleId, RuleStatus.ACTIVE)` returns the rule's ACTIVE version, of which there is at most one.
  - `ConditionSet.from(Map)` parses a stored `condition_json`.
  - `RuleEvaluator.holds(Condition, FeatureVector, Double score)` is package-private static and holds the condition semantics: score comes from the `score` argument, a null actual value never holds, and it implements the operators. It takes a `FeatureVector`, and `FeatureVector.of` throws unless the map has exactly the 19 catalog keys. So stored `features_json` can't be passed through `FeatureVector` safely: test fixtures such as `CaseFixtures.decision` store partial maps like `{"amount": 250000, "tx_count_1h": 2}`.
- **Cases** (`.../cases/`):
  - `FraudCase`, `CaseStatus` (`OPEN`, `IN_REVIEW`, `RESOLVED`), `CaseLabel` (`CONFIRMED_FRAUD`, `DISMISSED`).
  - Schema (`src/main/resources/db/migration/V1__schema.sql`): `fraud_case(decision_id unique → decision, status, label nullable)`, and `decision(score numeric(5,4) nullable, features_json jsonb not null)`.
- **JSON**: Jackson 3 (`tools.jackson.databind.json.JsonMapper`, injectable as a bean, as in `model.ModelRegistry`). Plain SQL uses `JdbcClient`, as in `RuleService.shadowStats`.
- **Tests** (`src/test/java/com/monedasegura/decision/`):
  - `rule/RuleLifecycleTests` shows the pattern: MockMvc + `TestcontainersConfiguration` + `TestAuth`, committed rows deleted in `@AfterEach`, and `insertHit` to seed a shadow hit. Its `seedShadowRun` currently fakes `backtest_json` with SQL.
  - `cases/CaseFixtures` (`@TestComponent`) inserts customers, transactions, decisions and cases. It has `deleteAllCases()`.
  - `rbac/TestAuth.createUser(RoleCode...)` returns a user with an `authorization` header. `ANALYST` lacks `RULE_WRITE`, and `RISK_LEAD` has `RULE_WRITE` and `RULE_APPROVE`.

## Requirements
1. **Endpoint.** Add `POST /rules/{ruleId}/versions/{version}/backtest` to `RuleController`, annotated `@PreAuthorize("hasAuthority('RULE_WRITE')")`. It delegates to a new `rule.BacktestService` and returns the `Backtest` body with 200 and `application/json`.
2. **Not found and state.** An unknown rule returns 404 "Rule not found". An unknown version of an existing rule returns 404 "Rule version not found". Use the same `NotFoundException` messages as `RuleService`. A version whose status is not `DRAFT` or `SHADOW` returns 409 `ConflictException` problem+json and stores nothing.
3. **Locking.** `BacktestService.run` is one `@Transactional` method:
   - It first locks the rule row with `RuleRepository.findForUpdate`, as `RuleService.locked` does, and holds the lock until it commits. An `update()` or `shadow()` running at the same time then can't interleave with the run.
   - It doesn't change any version's status and doesn't call `ActiveRuleCache.invalidate()`.
4. **Dataset.**
   - Every row of `fraud_case` with `status = 'RESOLVED'` and `label` in (`CONFIRMED_FRAUD`, `DISMISSED`), joined to its `decision` for `features_json` and `score`.
   - `CONFIRMED_FRAUD` counts as positive and `DISMISSED` as negative.
   - `OPEN` and `IN_REVIEW` cases, and any `RESOLVED` row with a null label, are not read and not counted.
   - `decision.score` becomes a `Double`, and SQL NULL stays null.
5. **Paging.**
   - Read the dataset with `JdbcClient` in keyset pages ordered by `fraud_case.id`, using a package-visible page-size constant (500).
   - Update the counts for each page, then let the page go. At no point hold more than one page of rows or parsed feature maps.
   - Parse each `features_json` into a `Map<String, Object>` with the injected `JsonMapper`.
6. **One copy of the matching logic.**
   - Refactor `RuleEvaluator.holds` so the core takes the feature values as a `Map<String, Object>`. The existing `FeatureVector` path calls it with `features.asMap()`.
   - Add one package-visible static helper on `RuleEvaluator` that returns whether every condition of a `ConditionSet` holds for a feature map and a score: `matches(ConditionSet, Map<String, Object>, Double)`.
   - `RuleEvaluator.evaluate` and `BacktestService` both use that helper. No operator or null logic is duplicated anywhere.
   - Existing `RuleEvaluatorTests` keep passing unchanged.
7. **Counts.**
   - For the candidate (`ConditionSet.from(version.getConditionJson())`), a case is "flagged" when `matches` is true:
     - TP = flagged and positive
     - FP = flagged and negative
     - FN = not flagged and positive
     - TN = not flagged and negative
   - When the rule has an ACTIVE version (`findByRuleIdAndStatus(ruleId, ACTIVE)`), its counts are computed in the same pass over the same cases. Otherwise `active` is null.
   - `casesEvaluated` is the number of cases counted, so for each counts object, TP+FP+FN+TN = `casesEvaluated`.
8. **Result and storage.**
   - Add Java records `Backtest(Instant runAt, long casesEvaluated, BacktestCounts candidate, BacktestCounts active)` and `BacktestCounts(long truePositives, long falsePositives, long falseNegatives, long trueNegatives)` in `rule`, with field names exactly as in the contract. `runAt` is the time of the run.
   - Convert the record to a `Map<String, Object>` with the `JsonMapper`, so `runAt` is an ISO 8601 string, and set it as the version's `backtestJson`. A second run overwrites the first.
   - The POST response and the `backtest` field of the next `GET /rules/{ruleId}/versions/{version}` carry the same values. `active` is present as JSON `null` when there is no active version, not omitted.
9. **No new schema.** Nothing changes in `db/migration`, `factory/checks.sh` or `factory/config.json`.
10. **Tests.**
    - Add `src/test/java/com/monedasegura/decision/rule/BacktestTests.java` (Testcontainers + `TestAuth`), covering every acceptance criterion below.
    - It starts each test with no `fraud_case` rows and deletes every committed row it creates afterwards: cases, decisions, transactions, customers, hits, rule versions and rules. A rule it activates must not leak into other test classes' live evaluation.
    - Insert decisions with chosen `features_json` and `score` as needed: extend `CaseFixtures` with an overload or use `JdbcClient`.
11. **Docs.** In `AGENTS.md`, extend the "Rules." bullet under "This repo" with one sentence: backtests go through `rule.BacktestService`, which matches with `RuleEvaluator`'s condition logic and stores the result in `backtest_json`.

## Acceptance criteria
1. **Counts.** In `BacktestTests`, a test sets up:
   - a rule whose version 1 is ACTIVE (reached through create, shadow, shadow hit, backtest, submit and approve by a second `RISK_LEAD`), and a version 2 in DRAFT or SHADOW;
   - 4 `RESOLVED` cases: 2 `CONFIRMED_FRAUD` and 2 `DISMISSED`, whose features make version 2 match exactly 1 confirmed and 1 dismissed case.

   `POST .../versions/2/backtest` returns 200 with:
   - `casesEvaluated` 4;
   - `candidate` `{truePositives:1, falsePositives:1, falseNegatives:1, trueNegatives:1}`;
   - `active` equal to the counts version 1's condition gives on those cases, asserted as explicit numbers.

   Verify with `./mvnw -B verify -Dtest=BacktestTests`.
2. **Stored.** In the same test, `GET .../versions/2` returns a `backtest` equal to the POST body. The `rule_version.backtest_json` row has keys `runAt`, `casesEvaluated`, `candidate` and `active`.
3. **No active version.** A rule with no ACTIVE version returns `"active": null`.
4. **Ignored cases.** With extra `OPEN` and `IN_REVIEW` cases present, `casesEvaluated` still counts only the `RESOLVED` ones.
5. **Null score.** A resolved case whose decision has a null score (degraded) is not flagged by a version with a `score >= x` condition. A test asserts it counts as FN or TN.
6. **409.** Backtest on a `PENDING_APPROVAL` version and on an `ACTIVE` version returns 409 with `Content-Type: application/problem+json`, and `backtest_json` stays as it was.
7. **403.** A user created with only `ANALYST`, which lacks `RULE_WRITE`, gets 403 on the backtest endpoint.
8. **404.** An unknown `ruleId`, or an unknown version of an existing rule, returns 404.
9. **Submit after backtest.** Through the HTTP lifecycle (create, shadow, one shadow hit inserted with SQL, `POST .../backtest`, then `POST .../submit`), submit returns 200 with status `PENDING_APPROVAL`. No `backtest_json` is set with SQL in this test.
10. **Paging.** With more resolved cases than one page (page-size constant + 1 or more, inserted with SQL), the counts sum to the total and match the expected split.
11. **Single matching logic.** `grep -n "case Operators" src/main/java -r` shows the operator switch only in `RuleEvaluator.java`, and `RuleEvaluatorTests` passes unchanged.
12. **Docs.** `AGENTS.md` mentions `BacktestService` in the "Rules." bullet.

## Out of scope
- Backtesting against unlabeled decisions or the Sparkov seed, comparing whole rule sets, charts, and metrics beyond the four counts (precision, recall and the like).
- Changing `submit`, `update` or any other lifecycle rule. They already behave as required.
- Async or background backtests, a backtest history table, migrations, and new endpoints such as GET backtest.
- Changing `decision-api.yaml`, `model.md` or any file in `monedasegura-infra`.
- Rewriting the existing `RuleLifecycleTests.seedShadowRun` SQL shortcut.
- Editing `factory/checks.sh` or `factory/config.json`.

## Assumptions
- **The rule row stays locked for the whole run.** A few thousand cases take seconds, and the lock keeps the stored backtest consistent with the condition it was computed for.
- **Null-label rows are skipped.** A `RESOLVED` case with a null label can't be positive or negative, so it is ignored rather than causing an error.
- **Matching uses a feature map, not a `FeatureVector`.** Stored `features_json` may not have exactly the current 19 keys, and a missing feature already "never holds".
- **The page size is 500.** It is small enough to bound memory and large enough to keep round-trips few for "a few thousand cases in seconds".
- **`runAt` is the server time at the start of the run, serialized as ISO 8601 UTC.** This matches how other `Instant` fields in the API are serialized.
