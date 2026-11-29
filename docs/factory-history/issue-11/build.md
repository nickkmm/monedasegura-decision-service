STATUS: READY

# Build: Rule engine: condition validation, evaluation and verdict

## Summary
- Adds a pure rule engine in `rule`: parse and validate `condition_json`, evaluate every ACTIVE and SHADOW version, and compute the verdict of model.md §5.
- `ActiveRuleCache` loads evaluable versions from Postgres (one fetch-join query), reloads after `invalidate()` and when older than 30 s.
- `Severity` orders `Verdict` and `RuleAction`.
- No endpoint, migration or hit persistence; draft PR #32 is open.
- Rounds 2 and 3: both gate failures were a Windows file lock on the built jar after all 103 tests passed, not a code problem. No code changed. Round 3 deleted the worktree's `target/` so the gate builds it fresh.

## Changes
- `rule/Condition.java`, `rule/ConditionSet.java`: records for the condition model. `ConditionSet.from(Map)` builds a set from stored `condition_json`.
- `rule/ConditionError.java`: `{field, message}` error record.
- `rule/Operators.java` (package-private): the seven operators and the ones each `FeatureType` allows.
- `rule/ConditionValidator.java` (`@Component`): `validate(Object)` returns every error, with paths `condition.all`, `condition.all[i]`, `.feature`, `.op` and `.value`. Numbers must be JSON numbers. `in` needs a non-empty array of the feature's type. Category values must be in `allowedValues`.
- `rule/Severity.java`: `VERDICT_ORDER`, `ACTION_ORDER`, `toVerdict(RuleAction)` and `max(Verdict, Verdict)`.
- `rule/RuleEvaluator.java` (`@Service`): `evaluate(FeatureVector, Double score)` gives one hit per version with `shadow = status == SHADOW`. Numbers are compared as doubles and null values never match. The verdict is the most severe matched ACTIVE action, or APPROVE. The package-private static `holds(...)` is used by the operator tests.
- `rule/Evaluation.java`, `rule/RuleHitResult.java`, `rule/ActiveRule.java` (immutable snapshot, no JPA entities), `rule/ActiveRuleSource.java` (interface).
- `rule/ActiveRuleCache.java` (`@Component`): a volatile immutable snapshot loaded in a read-only `TransactionTemplate`. Reloads are synchronized and the 30 s staleness check runs on `rules()`. `invalidate()` is synchronized, so it cannot be lost during a reload in progress.
- `rule/RuleVersionRepository.java`: `findWithRuleByStatusIn(Collection<RuleStatus>)` with `JOIN FETCH v.rule`.
- `AGENTS.md`: a "Rules" bullet in "This repo (monedasegura-decision-service)".
- Tests in `src/test/java/com/monedasegura/decision/rule/`: `RuleFixtures`, `RuleEvaluatorTests`, `ConditionValidatorTests`, `SeverityTests`, `ActiveRuleCacheTests`.

## Acceptance criteria
1. [x] Seed rules scenarios: `RuleEvaluatorTests` covers these cases, and each one asserts exactly 5 hits:
   - `highScoreBlocks`: 0.95 gives BLOCK.
   - `mediumScoreReviews`: 0.7 gives REVIEW.
   - `velocityBlocksOnALowScore`: 0.2 with tx_count_1h 6 gives BLOCK.
   - `withoutScoreTheOtherRulesDecide`: null score with amount 3500000 and a new device gives REVIEW, and the SCORE_BLOCK and SCORE_REVIEW hits have matched=false.
   All pass in `./mvnw -B verify`.
2. [x] SHADOW BLOCK version: `shadowHitIsRecordedButDoesNotCount` uses an `is_night = true` shadow rule. The verdict is APPROVE and its hit has matched=true and shadow=true. The test passes.
3. [x] Operators: the `@ParameterizedTest evaluatesEachOperator` has 26 cases covering all seven operators, each with matching and non-matching cases. They include `in` on category, `!=` on a boolean, `=` with 5, 5L and BigDecimal 5 against 5.0, `in` with numeric elements `[0, 1, 2.0]`, and null feature values. All pass.
4. [x] `ConditionValidatorTests` returns these paths:
   - unknown feature: `condition.all[0].feature`
   - `>` on is_new_device: `condition.all[0].op`
   - `"5"` for amount: `condition.all[0].value`
   - unknown category, scalar and in-array: `condition.all[0].value`
   - empty `all`: `condition.all`
   All five seed conditions return no errors. 12 tests pass.
5. [x] `ActiveRuleCacheTests.reloadsAfterInvalidateAndSkipsOtherStatuses` runs in Testcontainers:
   - The first evaluation gives APPROVE.
   - The test inserts rule NIGHT_TRAVEL, created by `seed.author`, with ACTIVE, DRAFT, SHADOW and RETIRED versions. Before `invalidate()` the hit count is unchanged.
   - After `invalidate()` the verdict is BLOCK and hits include the ACTIVE and SHADOW versions but not DRAFT or RETIRED. The ACTIVE hit equals `RuleHitResult(activeId, ruleId, "NIGHT_TRAVEL", 2, BLOCK, true, false)`.
   `loadsTheSeedRules` checks the five seed rules and their parsed conditions. Both tests pass.
6. [x] Severity ordering: `SeverityTests` (3 tests) passes.
7. [x] AGENTS.md bullet: the "Rules" bullet is in the "This repo" section (commit 49c99a8).
8. [x] No migration change and no new controller: `git diff origin/develop --stat -- src/main/resources/db/migration/` printed nothing, and `grep -rl @RestController src/main/java/.../rule/` printed nothing.

## Validation
- `bash factory/checks.sh` (`./mvnw -B verify`) passed in round 1 with BUILD SUCCESS: 103 tests, 0 failures, 0 errors.
- Round 2: `bash factory/checks.sh` passed again on commit 49c99a8 with BUILD SUCCESS, exit 0, 103 tests and 0 failures. The `spring-boot:repackage` step completed this time.
- Round 3: as the coordinator asked, I did not run `checks.sh`, so the gate's run is the only build in `target/`. The latest evidence is the round-2 gate log (round-2/checks.log): 103 tests, 0 failures, 0 errors, and only the repackage rename failed.
- `git status --porcelain` is clean after the commits.

## Log
### Round 1
- Implemented spec.md: rule model, validator, evaluator, severity, rule source and cache, the repository query, the AGENTS.md bullet and the tests.
- Ran the gate; it passed on the first run.
- Committed in two commits (a6035db for the engine and tests, 49c99a8 for docs), pushed `factory/004-add-the-rule-engine` and opened draft PR #32 against `develop`.

### Round 2
- Gate failure (round-1/checks.md): `./mvnw -B verify` exited 1, but all 103 tests passed. The failing step was `spring-boot:repackage`, which reported `Unable to rename 'target/decision-service-0.0.1-SNAPSHOT.jar' to '...jar.original'`. On Windows that means another process held the jar open.
- Cause: my round-1 `checks.sh` run (finished about 22:51) and the gate's run (22:53 to 22:54) used the same worktree `target/` folder back to back. OneDrive syncs this folder (`Documentos` is under OneDrive) and can briefly lock new files in it.
- What I did: I confirmed the jar is no longer locked (a rename worked) and re-ran `bash factory/checks.sh` on the unchanged commit 49c99a8, which passed with exit 0. I changed no code: the failure was not in the branch, and `factory/checks.sh` is protected.
- The local HEAD and `origin/factory/004-add-the-rule-engine` are both 49c99a8, so there was nothing new to push.
- Risk: if the gate hits the lock again, the fix is in the environment, not this branch. Excluding `.worktrees/` or `target/` from OneDrive sync, or moving the checkout out of OneDrive, would stop it.

### Round 3
- Gate failure (round-2/checks.md): the same failure as round 1 on commit 49c99a8. All 103 tests passed, then `spring-boot:repackage` could not rename `target/decision-service-0.0.1-SNAPSHOT.jar` to `...jar.original`. My round-2 `checks.sh` run again finished just before the gate's run in the same `target/`.
- Looking for a real cause: no `java.exe` or `javaw.exe` process was running (checked with `Get-CimInstance Win32_Process`), so no leftover Maven or test fork holds the jar. The code doesn't affect packaging, and nothing on the branch touches the build. That leaves OneDrive, which syncs this folder and can lock the 61 MB jar it just saw written, as the likely cause.
- What I did:
  - Deleted the worktree's `target/` folder. `git check-ignore` confirms it is ignored build output, and `test -e target` confirms it is gone, so the gate builds from scratch with no earlier jar for OneDrive to hold.
  - Did not run `checks.sh` afterwards, so the gate's run is the only one touching `target/`.
  - Changed no code.
- State: `git status --porcelain` is empty, and HEAD and `origin/factory/004-add-the-rule-engine` are both 49c99a8, so the branch is pushed with nothing pending. Draft PR #32 is unchanged.
- If the gate still fails at repackage, the fix is in the environment, not this branch. Excluding `.worktrees/` or `target/` from OneDrive sync, or moving the checkout out of OneDrive, would stop it. `factory/checks.sh` is protected, so I didn't touch it.
