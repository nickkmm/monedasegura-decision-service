# Daily, manual and bootstrap retraining with the quality gate

> Issue #21: Add daily and manual retraining with the quality gate

## Summary
- One retraining flow in the `model` package. `TrainingSetBuilder` builds the labeled rows. `RetrainingService.run` calls the scoring-service `/retrain`, registers a CANDIDATE, runs the quality gate and activates the candidate when the gate passes.
- Three triggers call it: a daily 02:00 `America/Bogota` cron, `POST /models/retrain` (`MODEL_TRAIN`) and a one-shot async bootstrap at startup on a fresh stack.
- The pieces it builds on are reused, not rebuilt: `ScoringModelClient.retrain`, `ModelActivationService.activate`, `FeatureService.compute` and `ModelRegistry.describe`.
- It adds one new `web` exception for 503. The cron and the bootstrap are off in tests, and the scoring-service is always the `ScoringStub`.
- Risk is high: a passing run switches the model that scores live traffic.

## Context
- **Contract and docs** (in `<main checkout>/../monedasegura-infra/docs/`; never edit them):
  - `model.md` §8 describes retraining and the quality gate, and §2 describes `model_version.metrics_json`, which holds the `Metrics` plus `qualityGate`.
  - `data.md` §4: `scenario` and `source` are never features.
  - `api/decision-api.yaml` defines `POST /models/retrain` (`retrainNow`, `x-required-permission: MODEL_TRAIN`, 201 `ModelVersion`, 401/403/409/503) and `ModelVersion.qualityGate` (check names `MIN_NEW_LABELS`, `PR_AUC_NOT_WORSE`, `RECALL_NOT_WORSE`).
  - `api/scoring-api.yaml` defines `/retrain`: `RetrainRequest`, `TrainingRow` (label 0/1), `TrainedModel`, `Metrics`, 409 when the version exists, 422 for too few rows or a single class.
- **Model registry** (`src/main/java/com/monedasegura/decision/model/`):
  - `ModelVersion` (entity; `metricsJson` is a `Map<String,Object>`, `trainedBy` is a lazy `AppUser`) and `ModelVersionRepository` (`findByStatus`, `findFirstByStatusOrderByTrainedAtDesc`, `findAllByOrderByTrainedAtDesc`).
  - `ModelStatus` and `ModelTrigger` (`SCHEDULED`, `MANUAL`).
  - `ModelRegistry.describe(ModelVersion)` (package-private, needs an open transaction) maps a row to `ModelVersionResponse`, including `qualityGate`, which it reads from `metricsJson.qualityGate`. `ModelVersionResponse.QualityGate` and `Check(name, passed, detail)` already exist.
  - `ModelActivationService.activate(UUID)` is the only way to make a version ACTIVE. It calls `PUT /active-model` outside a transaction, retires the previous ACTIVE row and throws `ConflictException` when the scoring-service cannot load the file. It reads the candidate through the repository, so the candidate must already be committed.
  - `ModelController` already serves `GET /models` and `POST /models/{modelId}/activate`.
  - `ModelSyncScheduling` shows the scheduling pattern to copy: `@Configuration(proxyBeanMethods = false)`, `@EnableScheduling`, `@ConditionalOnBooleanProperty("…enabled")`, and a `@Scheduled` method that delegates to a bean. `decision.DegradedDecisionSweeperScheduling` follows the same pattern.
- **Scoring client** (`scoring/`):
  - `ScoringModelClient.retrain(RetrainRequest)` never throws. It returns one of the `RetrainOutcome` cases: `Trained(TrainedModel)`, `VersionExists(detail)` (409), `Rejected(detail)` (422) or `Unavailable(reason, detail)` (unreachable, timeout or other status).
  - `RetrainRequest(version, trigger, rows, validationFraction, randomSeed)`, `TrainingRow(FeatureVector features, int label)`, `TrainedModel(version, algorithm, artifactUri, sha256, featureSchemaVersion, metrics, trainedAt)` and `Metrics(prAuc, rocAuc, precision, recall, rows, positives, featureImportance)`.
- **Features** (`feature/`):
  - `FeatureService.compute(FeatureInput)` (read-only transaction) computes the 19-feature `FeatureVector`. `FeatureInput` takes `occurredAt` and `excludeTransactionId`, which gives point-in-time features with the transaction itself left out.
  - `PostgresRecentActivitySource` is the only `RecentActivitySource`, so `compute` is already the Postgres path.
  - `FeatureVector.of(Map)` accepts exactly the catalog names, so `scenario` and `source` cannot get in.
- **Labels and seed:**
  - `cases.FraudCase` has a `decision` (lazy), `status` (`CaseStatus.RESOLVED`), `label` (`CaseLabel.CONFIRMED_FRAUD` / `DISMISSED`) and `resolvedAt`. Its repository is `cases.FraudCaseRepository`.
  - `decision.Decision` has `kind` (`DecisionKind.ORIGINAL` / `REEVALUATION`) and `featuresJson`, and `decision.DecisionRepository.findFirstByTransactionIdAndKind` finds a transaction's ORIGINAL decision.
  - `transaction.Transaction` has `source` (`TransactionSource.SEED_DATASET`), `scenario` (`Scenario.DATASET_FRAUD`), `type` (`TransactionType.BALANCE_QUERY`), `occurredAt`, `customer`, `device`, `category`, `amount`, `latitude`, `longitude` and `counterparty`.
- **Web:** `web.ApiExceptionHandler` maps `ConflictException` to 409 problem+json and has no 503 mapping yet. `rbac.CurrentUser.id()` gives the caller's id.
- **Async:** `DecisionServiceApplication` already has `@EnableAsync`, and `decision.DecisionPublisher` uses `@Async`.
- **Config:** `src/main/resources/application.yml` holds the defaults. `src/test/resources/config/application.yml` turns the background jobs off in tests (`scoring.model-sync.enabled: false`, `reevaluation.sweeper.enabled: false`).
- **Tests:**
  - `scoring.ScoringStub` (JDK `HttpServer`; `answer(method, path, status, body[, delayMillis])` and `requests(method, path)`) is wired in through `@DynamicPropertySource` `scoring.base-url`, as in `model.ModelSyncTests`.
  - `model.ModelFixtures` inserts `model_version` rows, and `cases.CaseFixtures` creates cases.
  - `rbac.TestAuth` creates users and tokens. `DATA_SCIENTIST` holds `MODEL_TRAIN`, and `ANALYST` (for example) does not.

## Requirements
1. **Properties.**
   - Add a `@ConfigurationProperties("retraining")` record in `model`, for example `RetrainingProperties`, with three settings:
     - `seedLimit`: an `Integer`; null or unset means unlimited.
     - `minNewLabels`: an `int`, default 50.
     - `seedBatchSize`: an `int`, default 1000.
   - Register the record, for example with `@EnableConfigurationProperties` on a `model` configuration class.
   - Add a `retraining:` block to `src/main/resources/application.yml` with `schedule-enabled: true`, `bootstrap-enabled: true` and `min-new-labels: 50`. Leave `seed-limit` unset and add a comment saying unset means unlimited.
   - Add `retraining.schedule-enabled: false` and `retraining.bootstrap-enabled: false` to `src/test/resources/config/application.yml`, each with a comment in the style of the existing ones.
2. **`model.TrainingSetBuilder`** (a Spring bean) has a `build()` method that returns `List<TrainingRow>`:
   - **Labeled rows.** For every `fraud_case` with `status = RESOLVED`, take the ORIGINAL decision of that case's transaction (the transaction of `fraud_case.decision`). Build `FeatureVector.of(decision.featuresJson)` and set the label to 1 for `CONFIRMED_FRAUD` and 0 for `DISMISSED`. OPEN and IN_REVIEW cases produce no row. Load them with one fetch-join query (add it to `FraudCaseRepository` or use a JPQL/`JdbcClient` query inside the builder), never one query per case.
   - **Seed rows.** For every transaction with `source = SEED_DATASET` and `type <> BALANCE_QUERY`, compute features with `FeatureService.compute`. Build the `FeatureInput` from the transaction's own fields, with `occurredAt` set to the transaction's `occurred_at` and `excludeTransactionId` set to its id. The label is 1 when `scenario = DATASET_FRAUD`, else 0.
   - Read the seed transactions in a stable order (`occurred_at`, then `id`), in pages of `seedBatchSize`, and stop at `seedLimit` rows when it is set.
   - Compute the seed rows once per application instance and keep them in memory. Later `build()` calls reuse the cached list and recompute only the labeled rows. Make the cache thread-safe. Add a package-private method that clears the cache, for tests only.
   - A row's `features` holds only the 19 catalog names. `scenario` and `source` are never put into any row. Since every row goes through `FeatureVector.of`, this is enforced by construction.
3. **`model.RetrainingService.run(ModelTrigger trigger, UUID userId)`** returns a `ModelVersionResponse`. `userId` is null for SCHEDULED.
   1. **Lock.** Only one run happens at a time in the instance. Take a non-blocking lock (`ReentrantLock.tryLock()` or an `AtomicBoolean`). If it is already held, throw `ConflictException("A retraining run is already in progress")` at once. Release the lock in `finally`.
   2. **Version.** The next version is `v{n+1}`, where `n` is the highest numeric suffix among all `model_version.version` values matching `v<digits>`, whatever their status. With no such rows the version is `v1`.
   3. **Retrain call.** Build the rows with `TrainingSetBuilder.build()` and call `ScoringModelClient.retrain(new RetrainRequest(version, trigger, rows, null, 42))`. Hold no database transaction during this call, which can take up to 120 s. Map the outcomes this way:
      - `Unavailable`: throw the new `web.ServiceUnavailableException` with the outcome's detail. `ApiExceptionHandler` maps it to 503 `application/problem+json`.
      - `VersionExists` or `Rejected`: throw `ConflictException` with the scoring detail, which gives 409.
      - Nothing is registered in any of these three cases.
   4. **Register.** On `Trained`, insert a `model_version` row with these values, in its own committed transaction:
      - `status = CANDIDATE`.
      - `version` = the requested version.
      - `algorithm`, `artifactUri`, and `artifactSha256 = sha256`, all from the `TrainedModel`.
      - `trigger`, and `trainedBy` = the user with `userId` (null when `userId` is null).
      - `trainedAt` = `TrainedModel.trainedAt`, or now when it is null.
      - `metricsJson`: the `Metrics` fields (`prAuc`, `rocAuc` only when non-null, `precision`, `recall`, `rows`, `positives`, `featureImportance`) plus `qualityGate` from step 5.
   5. **Quality gate.** Compute the gate before the insert, against the current ACTIVE row (`findFirstByStatusOrderByTrainedAtDesc(ACTIVE)`). The gate is `{passed, checks:[…]}` with the three checks in this order, and `passed` is true only when all three pass:
      - `MIN_NEW_LABELS` passes when the count of `fraud_case` rows with `status = RESOLVED` and `resolved_at > active.trainedAt` is at least `minNewLabels`. Add a count query to `FraudCaseRepository`.
      - `PR_AUC_NOT_WORSE` passes when `candidate.prAuc >= active.prAuc`, with `active.prAuc` read from the active row's `metricsJson`.
      - `RECALL_NOT_WORSE` passes when `candidate.recall >= active.recall - 0.02`. The comparison must tolerate floating-point error: a candidate at exactly `active - 0.02` passes, for example compare with an epsilon of `1e-9`.
      - Every check has a non-null `detail` with the compared numbers, for example `"49 cases resolved since v1; need 50"`, `"candidate 0.6800 vs active 0.7100"` and `"candidate 0.5300 vs active 0.5500 - 0.02"`.
      - With no ACTIVE row, all three checks pass, and each detail says there is no active model (bootstrap).
   6. **Activate or keep.** When the gate passed, call `ModelActivationService.activate(candidateId)` and return its response. When it failed, return the CANDIDATE through `ModelRegistry.describe`, inside a read-only transaction. If `activate` throws `ConflictException` (the scoring-service could not load the file), let it propagate: the row stays CANDIDATE with its gate stored.
4. **`web.ServiceUnavailableException`.** Add a `RuntimeException(String message)` and an `@ExceptionHandler` in `ApiExceptionHandler` that returns `ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage())`.
5. **Manual trigger.** Add `@PostMapping("/models/retrain")` with `@PreAuthorize("hasAuthority('MODEL_TRAIN')")` to `ModelController`, returning `ResponseEntity.status(201)`. It calls `RetrainingService.run(ModelTrigger.MANUAL, CurrentUser.id())`, and it takes no request body.
6. **Scheduled trigger.** Add a `model.RetrainingScheduling` class following the `ModelSyncScheduling` pattern, conditional on `retraining.schedule-enabled`. Its method is `@Scheduled(cron = "0 0 2 * * *", zone = "America/Bogota")` and calls `run(ModelTrigger.SCHEDULED, null)`. It catches every `RuntimeException` and logs it at WARN, so a failed or concurrent run never propagates out of the scheduler.
7. **Bootstrap.** Add a bean conditional on `retraining.bootstrap-enabled` that listens to `ApplicationReadyEvent` and runs off the startup thread (`@Async`). When `model_version` has no rows and at least one `SEED_DATASET` transaction exists, it calls `run(ModelTrigger.SCHEDULED, null)` once. It catches and logs every `RuntimeException`.
8. **Tests.** Add tests for every acceptance criterion below: `model.TrainingSetBuilderTests`, `model.RetrainingTests` (or a `RetrainingControllerTests` for the HTTP cases) and a scheduling test. They use Testcontainers through `TestcontainersConfiguration` and `ScoringStub` for `/retrain` and `/active-model`. Each test that depends on the database state cleans `model_version`, cases and seed data itself, and resets the seed cache.
9. **AGENTS.md.** Extend the **Models** bullet under "This repo" with three points:
   - Retraining goes only through `model.RetrainingService.run`, which holds the one-run lock and applies the quality gate. Training rows come from `model.TrainingSetBuilder`, which caches the seed rows.
   - `retraining.schedule-enabled` and `retraining.bootstrap-enabled` are off in tests, so call `run` directly.
   - `web.ServiceUnavailableException` gives 503.

   Also add `ServiceUnavailableException` to the list of `web` exceptions in the **Endpoints** bullet. Keep the text in English.

## Acceptance criteria
1. **Training set (`TrainingSetBuilderTests`).** The test sets up one CONFIRMED_FRAUD and one DISMISSED RESOLVED case, one OPEN case, one IN_REVIEW case, and `SEED_DATASET` transactions: at least one `DATASET_FRAUD`, one `NORMAL` and one `BALANCE_QUERY`. `build()` must then return:
   - exactly one row per RESOLVED case, whose `features.asMap()` equals that case's ORIGINAL decision `features_json`, with label 1 for CONFIRMED_FRAUD and 0 for DISMISSED;
   - one row per non-BALANCE_QUERY seed transaction, with label 1 for `DATASET_FRAUD` and 0 otherwise. Each seed row's features equal `FeatureService.compute` for a `FeatureInput` at that transaction's `occurred_at` with that transaction excluded. For a transaction preceded by an earlier one from the same customer, `tx_count_1h` counts only the earlier transaction;
   - no row for the OPEN or IN_REVIEW case, and no row whose feature keys include `scenario` or `source` (every row has exactly the 19 `FeatureCatalog.vectorNames()`).

   Verify with `./mvnw -B verify -Dtest=TrainingSetBuilderTests`.
2. **Seed limit and cache.** With `retraining.seed-limit` set to N, `build()` returns at most N seed rows. A second `build()` call does not recompute the seed rows. To check this, the test can insert a new seed transaction after the first build and see that the seed row count is unchanged, or it can spy on `FeatureService`. A case resolved between the two calls does appear in the second build.
3. **Bootstrap run (`RetrainingTests`).** The stub answers `POST /retrain` with a `TrainedModel` and `PUT /active-model` with 200. With no `model_version` rows, `run(MANUAL, user)` returns version `v1`, status `ACTIVE` and `qualityGate.passed = true` with three passing checks. The stub recorded one `PUT /active-model` request, and the `POST /retrain` body has `"version":"v1"`, `"randomSeed":42` and no `scenario` or `source` key anywhere in `rows`.
4. **Worse PR-AUC.** A second run whose stubbed metrics have a lower `prAuc` than v1 returns `v2` with status `CANDIDATE`, `qualityGate.passed = false` and `PR_AUC_NOT_WORSE.passed = false`, with the numbers in its `detail`. The database still has v1 `ACTIVE` and exactly one ACTIVE row, and no new `PUT /active-model` request was sent. `metrics_json.qualityGate` of the v2 row has the same content as the response.
5. **`MIN_NEW_LABELS` threshold.** With an ACTIVE model and 49 cases resolved after its `trained_at`, the check fails. With 50, it passes. Cases resolved before `trained_at` do not count.
6. **`RECALL_NOT_WORSE` threshold.** With active recall `r`, a candidate recall of exactly `r - 0.02` passes, and `r - 0.0201` fails. Use values that are not exact in binary floating point, for example `r = 0.55`.
7. **Manual endpoint, success.** `POST /api/v1/models/retrain` as a `DATA_SCIENTIST` returns 201 with `trigger: "MANUAL"`, `trainedBy.id` = the caller's id and a `qualityGate` object.
8. **Manual endpoint, run in progress.** While a run is in progress (the stub delays `/retrain`, and the first run is started on another thread), `POST /api/v1/models/retrain` returns 409 `application/problem+json`. After the first run finishes, a new call succeeds.
9. **Manual endpoint, scoring down.** When the stub answers `/retrain` with 500, or the base URL points to a closed port, `POST /api/v1/models/retrain` returns 503 `application/problem+json` and no `model_version` row is inserted.
10. **Manual endpoint, scoring 409 or 422.** When the stub answers `/retrain` with 409 or 422 and a problem `detail`, the endpoint returns 409 whose `detail` contains the scoring detail.
11. **Manual endpoint, no permission.** A user whose roles lack `MODEL_TRAIN` (for example `ANALYST`) gets 403 `application/problem+json`, and no `/retrain` request reaches the stub.
12. **Cron.** A test reads `RetrainingScheduling`'s `@Scheduled` method by reflection and asserts `cron = "0 0 2 * * *"` and `zone = "America/Bogota"`.
13. **Background jobs off in tests.** The test config has the scheduler and the bootstrap off. Verify that `src/test/resources/config/application.yml` contains `retraining.schedule-enabled: false` and `retraining.bootstrap-enabled: false`, and that `src/main/resources/application.yml` has both set to `true`.
14. **AGENTS.md.** `AGENTS.md` mentions `RetrainingService`, `TrainingSetBuilder`, `retraining.schedule-enabled`, `retraining.bootstrap-enabled` and `ServiceUnavailableException`.

## Out of scope
- Training in Java, uploading model files, drift or PSI, choosing hyperparameters or `validationFraction`.
- Changing the quality-gate thresholds or editing anything in `monedasegura-infra`.
- The dashboard alert for a failed gate, and any dashboard change.
- A Flyway migration: the `model_version` and `fraud_case` columns already exist, and no table changes are needed.
- A distributed or database lock across instances, and retry logic for a failed scheduled run.
- Changing `ModelActivationService`, `ModelSync`, `ScoringModelClient` or the `/score` circuit breaker.
- A Redis feature path for seed rows, or any change to `FeatureService` or the feature definitions.
- Any request body or query parameter on `POST /models/retrain`.
- Modifying `factory/checks.sh` or `factory/config.json`.

## Assumptions
- **Version numbering.** `n` in `v{n+1}` is the highest numeric suffix over all rows, not the row count, so gaps and retired rows cannot produce a duplicate version.
- **In-process lock.** The run lock is in-process. The MVP runs one decision-service instance, and the issue asks only for one run at a time.
- **Scheduled and bootstrap failures.** These two triggers only log a failure: they have no caller to return a 503 or 409 to.
- **Activation failure after a passing gate.** If activation fails, the endpoint returns 409 and the row stays CANDIDATE with its gate stored. This is how `ModelActivationService` already reports a failed load, and a data scientist can then activate the row manually.
- **Which decision gives the label.** A resolved case's label comes from the ORIGINAL decision of the case's transaction, even when the case points at a REEVALUATION. The issue says "the ORIGINAL decision".
- **Which cases count as new labels.** `MIN_NEW_LABELS` counts cases with `resolved_at` strictly after the ACTIVE model's `trained_at`. "Resolved since" reads naturally as strictly after.
- **`trained_at` comes from the scoring-service.** `trained_at` is the scoring-service's `TrainedModel.trainedAt`, which marks when the model was trained, with now as the fallback.
- **Epsilon for the recall check.** The `RECALL_NOT_WORSE` comparison uses an epsilon of 1e-9, so a candidate at exactly `active - 0.02` passes, as acceptance criterion 3 of the issue requires, despite floating-point error.
- **Seed batch size.** `retraining.seed-batch-size` (default 1000) is an internal knob for "compute them in batches". It is not a product setting.
