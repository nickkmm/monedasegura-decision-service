STATUS: READY

# Build: Daily, manual and bootstrap retraining with the quality gate

## Summary
- `model.TrainingSetBuilder` builds the `/retrain` rows: resolved cases are labeled from their ORIGINAL decision's features, and the seed dataset gets point-in-time features. The seed rows are cached once per instance.
- `model.RetrainingService.run` uses a one-run lock and picks `v{n+1}`. It calls `/retrain` outside any transaction, registers a CANDIDATE with its quality gate, and activates it only when the gate passes.
- There are three triggers: `POST /models/retrain` (`MODEL_TRAIN`, 201), a daily 02:00 `America/Bogota` cron and an async bootstrap at startup. The cron and the bootstrap are off in tests.
- The new `web.ServiceUnavailableException` gives 503 problem+json. A scoring 409 or 422 becomes a 409.
- Draft PR #42. `factory/checks.sh` passes with 243 tests.

## Changes
- `web/ServiceUnavailableException.java` (new) and `web/ApiExceptionHandler.java`: a 503 `ProblemDetail` handler.
- `model/RetrainingProperties.java` (new): `@ConfigurationProperties("retraining")` with `seedLimit` (null means unlimited), `minNewLabels` (default 50) and `seedBatchSize` (default 1000). It is registered by the new `model/RetrainingConfiguration.java`.
- `cases/ResolvedLabel.java` (new) and `cases/FraudCaseRepository.java`:
  - `findResolvedLabels()` is one JPQL query that joins each RESOLVED case to the ORIGINAL decision of its transaction.
  - `countByStatusAndResolvedAtAfter` counts the new labels for the gate.
- `model/TrainingSetBuilder.java` (new):
  - Builds a labeled row for each resolved case, plus the seed rows.
  - Reads seed transactions with `source = SEED_DATASET` and `type <> BALANCE_QUERY`, ordered by `occurred_at, id`, in pages of `seedBatchSize` (LIMIT/OFFSET), and stops at `seedLimit`.
  - Computes each seed row with `FeatureService.compute`, at the transaction's own `occurred_at` with the transaction excluded.
  - Caches the seed rows behind a lock. `clearSeedCache()` is package-private, for tests.
- `model/ModelVersionRepository.java`: `findAllVersions()`, used to find the next `v<n>`.
- `model/RetrainingService.java` (new):
  - Takes the lock with `ReentrantLock.tryLock()` and throws 409 when it is held.
  - Sends the `/retrain` request with `randomSeed` 42 and no `validationFraction`. `Unavailable` gives 503; `VersionExists` and `Rejected` give 409.
  - Computes the gate against the ACTIVE row in the same committed transaction as the CANDIDATE insert. The recall check uses an epsilon of 1e-9. With no ACTIVE row, all three checks pass with the detail "No active model (bootstrap)".
  - Stores the gate in `metrics_json.qualityGate`.
  - When the gate passes, calls `ModelActivationService.activate`. Otherwise it returns the candidate through `ModelRegistry.describe` in a read-only transaction.
- `model/ModelController.java`: `POST /models/retrain`, `@PreAuthorize("hasAuthority('MODEL_TRAIN')")`, returns 201.
- `model/RetrainingScheduling.java` (new): `@Scheduled(cron = "0 0 2 * * *", zone = "America/Bogota")`, conditional on `retraining.schedule-enabled`. It logs every `RuntimeException` at WARN.
- `model/RetrainingBootstrap.java` (new): an `@Async` listener on `ApplicationReadyEvent`, conditional on `retraining.bootstrap-enabled`. It runs once when `model_version` is empty and a `SEED_DATASET` transaction exists, and logs failures.
- `transaction/TransactionRepository.java`: `existsBySource`.
- `src/main/resources/application.yml`: a `retraining:` block with `schedule-enabled: true`, `bootstrap-enabled: true`, `min-new-labels: 50` and a comment that an unset `seed-limit` means unlimited.
- `src/test/resources/config/application.yml`: `retraining.schedule-enabled: false` and `retraining.bootstrap-enabled: false`, with comments.
- Tests (new):
  - `model/RetrainingFixtures.java`: a fixture helper.
  - `model/TrainingSetBuilderTests.java`
  - `model/RetrainingTests.java`: service and HTTP tests.
  - `model/RetrainingSchedulingTests.java`: the cron and bootstrap unit tests.
- `AGENTS.md`:
  - The Models bullet now covers `RetrainingService.run`, `TrainingSetBuilder`, both properties and the 503 exception.
  - The Endpoints bullet now lists `ServiceUnavailableException`.

## Acceptance criteria
1. [x] **Training set.** `TrainingSetBuilderTests.labelsResolvedCasesFromTheOriginalDecisionAndSeedRowsFromPointInTimeFeatures` passes.
   - The test sets up a CONFIRMED_FRAUD case and a DISMISSED case. The DISMISSED case points at a REEVALUATION with different features. It also sets up an OPEN case, an IN_REVIEW case and DATASET_FRAUD, NORMAL and BALANCE_QUERY seed transactions.
   - `build()` returns exactly 4 rows. The two case rows equal `FeatureVector.of(features_json)` of the ORIGINAL decision, with labels 1 and 0. The two seed rows equal `FeatureService.compute` at their own `occurred_at` with the transaction excluded, with labels 1 and 0.
   - `tx_count_1h` is 0 for the first seed transaction and 1 for the second.
   - There is no row for the OPEN or IN_REVIEW case or for the REEVALUATION's features. Every row has exactly `FeatureCatalog.vectorNames()` and no `scenario` or `source` key.
2. [x] **Seed limit and cache.**
   - `stopsAtTheSeedLimit`: with `seedLimit` 2 and batch size 1, 3 seed transactions give 2 rows.
   - `reusesTheSeedRowsButReadsTheCasesAgain`: the first build gives 3 rows. The test then adds a seed transaction and resolves a case. The second build gives 4 rows: the seed rows are unchanged and the new case row has label 1. After `clearSeedCache()`, a build gives 5 rows.
3. [x] **Bootstrap run.** `RetrainingTests.theFirstRunPassesTheGateAndBecomesActive` passes.
   - The run returns `v1` with status ACTIVE and `qualityGate.passed = true`, with three passing checks in order.
   - The stub received one `PUT /active-model`.
   - The `/retrain` body has `"version":"v1"`, `"randomSeed":42` and no `validationFraction`. Each of its 2 rows has only `features` and `label`, the features have exactly the 19 catalog names, and the raw body contains neither `"scenario"` nor `"source"`.
4. [x] **Worse PR-AUC.** `aWorsePrAucStaysCandidateAndKeepsTheActiveModel` passes.
   - `v2` is CANDIDATE with `passed = false`. `PR_AUC_NOT_WORSE` failed with the detail `"candidate 0.6800 vs active 0.7100"`.
   - The stub received only one PUT. v1 is still ACTIVE and it is the only ACTIVE row.
   - `metrics_json.qualityGate` of the v2 row equals the response's `qualityGate`.
5. [x] **`MIN_NEW_LABELS`.** `minNewLabelsCountsOnlyCasesResolvedAfterTheActiveModel` passes.
   - The test resolves 3 cases before `trained_at` and 49 after it. The check fails with `"49 cases resolved since v1; need 50"`.
   - After one more case, the check passes with `"50 cases resolved since v1; need 50"`, the gate passes and v3 is activated.
6. [x] **`RECALL_NOT_WORSE`.** `recallMayDropByExactlyTwoPoints` passes. With active recall 0.55, a candidate at 0.53 passes and a candidate at 0.5299 fails. Both details have the form `"candidate 0.5300 vs active 0.5500 - 0.02"`.
7. [x] **Manual endpoint, success.** `aDataScientistRetrainsThroughTheEndpoint` passes. The response is 201 with `trigger: "MANUAL"`, `trainedBy.id` equal to the caller's id, and a `qualityGate` object with 3 checks.
8. [x] **Run in progress.** `aSecondRunWhileOneIsInProgressIsAConflict` passes.
   - The stub delays `/retrain` by 1.5 s, and the first run starts on another thread.
   - `POST /models/retrain` returns 409 problem+json with the detail "A retraining run is already in progress", and the stub received no extra `/retrain` request.
   - After the first run finishes, a new call returns 201 with `v2`.
9. [x] **Scoring down.** `anUnavailableScoringServiceIsA503AndRegistersNothing` passes. When the stub answers `/retrain` with 500, the endpoint returns 503 `application/problem+json` and there are 0 `model_version` rows.
10. [x] **Scoring 409 or 422.** `aScoringConflictOrRejectionIsA409WithItsDetail` passes. For a stub 409 and a stub 422, the endpoint returns 409 problem+json whose `detail` contains the scoring detail, and no row is inserted.
11. [x] **No permission.** `aUserWithoutModelTrainCannotRetrain` passes. `ANALYST` gets 403 problem+json, the stub received no `/retrain` request and no row is inserted.
12. [x] **Cron.** `RetrainingSchedulingTests.retrainsDailyAtTwoInTheMorningColombiaTime` reads the annotation by reflection and finds `cron = "0 0 2 * * *"` and `zone = "America/Bogota"`. `aFailedScheduledRunIsOnlyLogged` checks that a failed run does not propagate.
13. [x] **Background jobs off in tests.**
    - `grep -A5 ^retraining` shows `schedule-enabled: false` and `bootstrap-enabled: false` in `src/test/resources/config/application.yml`, and both set to `true` in `src/main/resources/application.yml`.
    - `theTestConfigurationHasNoScheduledOrBootstrapRetraining` asserts that the test context has no `RetrainingScheduling` or `RetrainingBootstrap` bean.
    - The bootstrap logic is covered by the unit tests `theBootstrapTrainsOnlyOnAFreshStackWithSeedData` and `theBootstrapSkipsWhenAModelExistsOrThereIsNoSeedData`.
14. [x] **AGENTS.md.** It mentions `RetrainingService`, `TrainingSetBuilder`, `retraining.schedule-enabled`, `retraining.bootstrap-enabled` and `ServiceUnavailableException` (checked with grep).

Extra: `theVersionFollowsTheHighestNumberEvenWithGaps` checks that with v7 and v3 present, the next version is v8.

## Validation
- `./mvnw -B verify -Dtest='TrainingSetBuilderTests,RetrainingTests,RetrainingSchedulingTests'`: passed (3 + 11 + 4 tests).
- `bash factory/checks.sh` (`./mvnw -B verify`) from the worktree: passed, BUILD SUCCESS, 243 tests, 0 failures.
- `git status --porcelain`: empty after the commits.

## Log
### Round 1
- Implemented the spec in three commits:
  - Map ServiceUnavailableException to 503 problem+json
  - Add daily, manual and bootstrap retraining with the quality gate
  - Document retraining in AGENTS.md
- Pushed `factory/015-add-daily-and-manual` and opened draft PR #42 against `develop`.
- No UI is involved, so no browser check was needed.
- The test fixture's `clean()` deletes all `fraud_case` rows, the decisions and rule hits of `SEED_DATASET` transactions, those transactions and all `model_version` rows. The full suite stays green with it.
