STATUS: READY

# Build: Model registry, manual activation and scoring model sync

## Summary
- `GET /models` (`MODEL_READ`) lists every model version, newest first, in the contract `ModelVersion` shape.
- `POST /models/{modelId}/activate` (`MODEL_TRAIN`) calls the scoring-service's `PUT /active-model` first. Only after a 200 does one transaction make the candidate ACTIVE and retire the previous ACTIVE row.
- `scoring.ScoringModelClient` wraps `/health`, `PUT /active-model` and `POST /retrain` with typed results. It never throws and skips the circuit breaker.
- `ModelSync` checks `/health` and re-sends the ACTIVE version when the scoring-service serves another one. `scoring.model-sync.enabled` runs it at startup and every 30 s; the setting is off in tests. The result goes into `ScoringHealth`.
- Draft PR: https://github.com/nickkmm/monedasegura-decision-service/pull/36

## Changes
- `scoring/ScoringModelClient.java`: three `RestClient`s on one HTTP/1.1 JDK `HttpClient`, with the same base URL, `X-Service-Token` and connect timeout as `ScoringClient`.
  - Read timeouts are 5 s (health), 30 s (activate) and 120 s (retrain). A package-private constructor lets tests pass shorter ones.
  - `detail` is the problem's `detail`, otherwise its `title`, otherwise `HTTP <status>`. Timeouts and connection errors report only the exception type, never the token or a URL.
- `scoring/HealthOutcome.java` (`Reported`, `Unreachable`), `ActivationOutcome.java` (`Loaded`, `Failed(reason, detail)` with `NOT_FOUND`, `SHA_MISMATCH`, `ERROR`, `TIMEOUT`) and `RetrainOutcome.java` (`Trained`, `VersionExists`, `Rejected`, `Unavailable(reason, detail)`): the typed results.
- `scoring/RetrainRequest.java`, `TrainingRow.java`, `TrainedModel.java`, `Metrics.java`: contract records. `rocAuc` is nullable, and a null `validationFraction` or `randomSeed` is left out of the request.
- `scoring/ScoringHealth.java`: an `AtomicReference` to an immutable `Snapshot(status, activeModel, checkedAt)`. It starts all null and has an `UNREACHABLE` constant.
- `scoring/ScoringConfiguration.java`: adds the `ScoringModelClient` and `ScoringHealth` beans.
- `rbac/UserRef.java`: the contract's `UserRef(id, fullName)`.
- `model/ModelVersionResponse.java`: the contract's `ModelVersion`, with nested `Metrics`, `QualityGate` and `Check`.
  - `trainedBy` is always serialized, as `null` when there is no trainer.
  - `qualityGate`, `rocAuc`, `rows`, `positives` and `Check.detail` are left out when null.
- `model/ModelRegistry.java`: `list()` runs in a read-only transaction, so the LAZY `trainedBy` loads. `describe()` maps `metrics_json` with the app `JsonMapper`.
- `model/ModelActivationService.java`: `activate(UUID)` does the following:
  - Unknown id: 404. Not a CANDIDATE: 409, without calling the scoring-service.
  - `setActiveModel` runs outside any transaction. If it fails, the result is a 409 `"The scoring-service could not load <version>: <detail>"` and the database is not touched.
  - After a successful load, a `TransactionTemplate` checks again that the row is still CANDIDATE, retires every ACTIVE row and activates the candidate.
- `model/ModelController.java`: `GET /models` and `POST /models/{modelId}/activate`, each with `@PreAuthorize`.
- `model/ModelSync.java`: `sync()` never throws. It records health, and re-sends the newest ACTIVE row when `activeModel` differs from it (including null). A failed load is logged at warn level.
- `model/ModelSyncScheduling.java`: `@Configuration @EnableScheduling @ConditionalOnBooleanProperty("scoring.model-sync.enabled")` with `@Scheduled(fixedDelay = 30, initialDelay = 0, timeUnit = SECONDS)`.
- `model/ModelVersionRepository.java`: adds `findAllByOrderByTrainedAtDesc`, `findByStatus` and `findFirstByStatusOrderByTrainedAtDesc`.
- `src/main/resources/application.yml`: sets `scoring.model-sync.enabled: true`. `src/test/resources/config/application.yml` sets it to `false`.
- `AGENTS.md`: adds the **Models** bullet after **Scoring**.
- Tests:
  - `scoring/ScoringStub.java` is a reusable JDK `HttpServer` stub that answers per method and path and records requests.
  - `scoring/ScoringModelClientTests.java`, `model/ModelRegistryTests.java` and `model/ModelSyncTests.java` cover the criteria.
  - `model/ModelFixtures.java` seeds the `model_version` rows.

## Acceptance criteria
1. [x] **Registry list.** Covered by `ModelRegistryTests.listsEveryVersionNewestFirstInTheContractShape` and `anAuditorCanListButAUserWithoutModelReadCannot`.
   - An ANALYST gets 200 with versions in the order v3, v2, v1.
   - v3 has `metrics.prAuc`, the `featureImportance` map, `qualityGate.passed`, `qualityGate.checks[0].name`, `trainedBy.id` and `trainedBy.fullName`.
   - v2 has `trainedBy` present as null and no `qualityGate` key.
   - An AUDITOR gets 200. A user with no roles gets 403 `application/problem+json`.
2. [x] **Activation succeeds.** Covered by `activatingTheCandidateLoadsItAndRetiresThePreviousActive`.
   - A DATA_SCIENTIST gets 200 with `status: ACTIVE`.
   - The stub received exactly one PUT. Its body keys are exactly `version`, `artifactUri` and `sha256`, equal to v3's row, and it carries the `X-Service-Token` header.
   - In the database, v3 is ACTIVE, v2 is RETIRED and the ACTIVE count is 1.
3. [x] **Activation rejected.** Covered by `aUserWithoutModelTrainCannotActivate`, `onlyACandidateCanBeActivated` and `anUnknownVersionIsNotFound`.
   - An ANALYST gets 403 and the stub receives no PUT.
   - Activating the ACTIVE or a RETIRED row returns 409 problem+json, with no PUT.
   - An unknown UUID returns 404 problem+json.
4. [x] **Scoring failure.** Covered by `aScoringFailureChangesNothing`. A 422 with detail `sha256 mismatch` returns 409 problem+json whose detail contains `sha256 mismatch`. v3 stays CANDIDATE, v2 stays ACTIVE, and the ACTIVE count is 1.
5. [x] **Model sync.** Covered by `ModelSyncTests`.
   - `reSendsTheActiveVersionOnlyWhenTheScoringServiceServesAnother`: with health DEGRADED/null, the stub gets one PUT with v2's version, URI and SHA, and the snapshot is DEGRADED, null, with a non-null `checkedAt`. After switching to UP/v2, the PUT total stays 1 and the snapshot is UP/v2.
   - `anUnreachableScoringServiceIsRecordedAndDoesNotThrow`: against a stopped stub, `sync()` does not throw and records UNREACHABLE, a null model and a `checkedAt`.
   - `sendsNothingWithoutAnActiveRow` is an extra test.
6. [x] **Scheduling.** Covered by `ModelSyncTests`.
   - `theDefaultTestConfigurationHasNoScheduledSync`: the test context has no `ModelSyncScheduling` bean, while `ModelSync` and `ScoringHealth` exist.
   - `whenEnabledTheSyncRunsAtStartup`: an `ApplicationContextRunner` with `scoring.model-sync.enabled=true` and the stub URL receives `GET /health` within 5 s, and the test never calls `sync()`.
7. [x] **`setActiveModel` mapping.** Covered by `ScoringModelClientTests`.
   - 200 maps to `Loaded`, and the request carries the exact body and the token.
   - 404 maps to `NOT_FOUND`, 422 to `SHA_MISMATCH("sha256 mismatch")`, 500 to `ERROR`, and a non-JSON 502 to `ERROR("HTTP 502")`.
   - A 3 s answer against a 1 s timeout maps to `TIMEOUT`, and a closed port to `ERROR`.
   - `health()` with `activeModel: null` returns null. No call throws, and the captured output does not contain the token.
8. [x] **`retrain` mapping.** Covered by `ScoringModelClientTests`.
   - 201 maps to `Trained` with `version`, `sha256`, `metrics.prAuc`, `featureImportance` and a null `rocAuc`.
   - 409 maps to `VersionExists`, 422 to `Rejected`, 503 to `Unavailable(ERROR)`, and a slow answer to `Unavailable(TIMEOUT)`.
   - The request body has `version`, `trigger`, `rows[0].features` and `rows[0].label`, and leaves out `validationFraction`.
9. [x] **Config and docs.**
   - `src/main/resources/application.yml` has `model-sync:` with `enabled: true` under `scoring:`.
   - `src/test/resources/config/application.yml` has `enabled: false`.
   - The AGENTS.md **Models** bullet names `ScoringModelClient`, `ModelActivationService`, `ScoringHealth` and `scoring.model-sync.enabled`.

## Validation
- `./mvnw -B test -Dtest='ModelRegistryTests,ModelSyncTests,ScoringModelClientTests'`: the first run failed one assertion that expected a key order in `featureImportance`, which jsonb does not keep. I changed it to an any-order check.
- `bash <main checkout>/factory/checks.sh` (`./mvnw -B verify`): passed with BUILD SUCCESS, 150 tests, 0 failures and 0 errors. The test log contains no scoring token.
- `git status --porcelain`: clean after the commits.

## Log
### Round 1
- Checked that the branch is `factory/009-add-the-model-registry`.
- Implemented the spec in four commits: scoring model client, registry list and activation, model sync with scheduling, and the AGENTS.md note. No migration.
- Added the three test classes plus the `ScoringStub` and `ModelFixtures` helpers.
- Ran the gate, which passed.
- Pushed the branch and opened draft PR #36.
- Design choices:
  - `ModelSync` re-sends the newest ACTIVE row (`findFirstByStatusOrderByTrainedAtDesc`).
  - The activation transaction retires every ACTIVE row via `findByStatus`.
  - The enabled-scheduler check uses a small `ApplicationContextRunner` context (scoring beans plus a mocked repository), so it needs no second Postgres container.
