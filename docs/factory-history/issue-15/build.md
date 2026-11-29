STATUS: READY

# Build: Model registry, manual activation and scoring model sync

## Summary
- `GET /models` (`MODEL_READ`) lists every model version, newest first, in the contract `ModelVersion` shape.
- `POST /models/{modelId}/activate` (`MODEL_TRAIN`) calls the scoring-service's `PUT /active-model` first. Only after a 200 does one transaction make the candidate ACTIVE and retire the previous ACTIVE row.
- `scoring.ScoringModelClient` wraps `/health`, `PUT /active-model` and `POST /retrain` with typed results. It never throws and skips the circuit breaker.
- `ModelSync` checks `/health` and re-sends the ACTIVE version when the scoring-service serves another one. `scoring.model-sync.enabled` runs it at startup and every 30 s; the setting is off in tests. The result goes into `ScoringHealth`.
- Round 2 makes the scheduler startup test, `ModelSyncTests.whenEnabledTheSyncRunsAtStartup`, deterministic. It was failing in CI. No production code changed.
- Round 3 merges `origin/develop`, which now includes PR #37 (`POST /transactions`), into the branch. In `ModelVersionRepository`, both sides' methods are kept. The full suite of both PRs passes: 167 tests.
- PR: https://github.com/nickkmm/monedasegura-decision-service/pull/36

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
   - `whenEnabledTheSyncRunsAtStartup`: the stub is started, given its answer and probed with a real HTTP request before the context starts. An `ApplicationContextRunner` with `scoring.model-sync.enabled=true` and the stub URL then waits up to 5 s for the startup sync to store its snapshot (`checkedAt` set). It then asserts that the stub received `GET /health` and that the stored status is `UP`. The test never calls `sync()`.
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
- Round 3:
  - After the merge, `./mvnw -B -q test-compile` passed.
  - `bash <main checkout>/factory/checks.sh`, first run: failed, 17 errors in `FeatureControllerTests` and `UserAdminControllerTests`. Each one was `ApplicationContext failure`, caused by `Testcontainers: Timed out waiting for log output matching '.*database system is ready to accept connections.*'`. The Postgres test container did not start in time on the shared Docker host, which was running 8 other containers. No test assertion failed.
  - `bash <main checkout>/factory/checks.sh`, rerun with no code change: passed with BUILD SUCCESS. All 24 test classes ran, 167 tests, 0 failures, 0 errors, and no container startup failures. Among them, `TransactionIngestionTests` (13) and `CustomerMaskerTests` (4) come from #37, and `ModelRegistryTests` (7), `ModelSyncTests` (5) and `ScoringModelClientTests` (7) come from this PR.
  - `gh pr view 36`: `mergeable: MERGEABLE`, with no conflicts left.
- Round 2:
  - `./mvnw -B test -Dtest=ModelSyncTests` passed, 5 tests.
  - As a deliberate reproduction, I made the stub delay its `/health` answer by 1.5 s. The stub records the request at once, which is the CI race. The fixed test still passed. The old poll would have exited on the recorded request and read a null status. I reverted the delay.
  - `bash <main checkout>/factory/checks.sh` passed twice. The first run's log totaled 133 tests and showed only 17 of the 22 classes. The surefire reports show the other five passing, but I reran rather than rely on that. The second run passed with BUILD SUCCESS: all 22 classes ran, 150 tests, 0 failures and 0 errors.
- Round 1:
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

### Round 2
- **Feedback 1** (`feedback-1.md`): CI failed in `ModelSyncTests.whenEnabledTheSyncRunsAtStartup` with `expected: "UP" but was: null`.
  - **Cause:** the test polled until the stub had *recorded* `GET /health`, then read `ScoringHealth` at once. The stub records a request before it answers, and `sync()` stores the snapshot only after the response is parsed. On a slow runner, the assertion ran before `ScoringHealth.record`, so the status was still null.
  - **About the `unreachable (ResourceAccessException)` line in the CI log:** it is on thread `main` and comes from `anUnreachableScoringServiceIsRecordedAndDoesNotThrow`, which targets a stopped stub on purpose. It is not from the scheduler.
  - **Fix (test only):**
    - The test now waits, bounded at 5 s, until the startup sync has stored its snapshot (`checkedAt` non-null). It then asserts that `/health` was received, that `checkedAt` is non-null and that the status is `UP`. The assertion is not weakened, and the test still never calls `sync()`.
    - `ScoringStub.awaitReady()` sends a real HTTP probe before the context starts, so the stub is known to be serving. The probe request is then removed from the recorded requests.
    - The connect timeout for that test context went from 500 ms to 2 s, so a slow runner cannot turn the single startup check into UNREACHABLE.
  - I used a bounded poll instead of adding Awaitility, because Awaitility is not on the test classpath.
- Commit `f76b7d7` "Wait for the startup model sync to finish in ModelSyncTests" is pushed to the branch, which updates PR #36.

### Round 3
- **Feedback 2** (`feedback-2.md`): PR #37 was merged into develop, and PR #36 conflicted in `ModelVersionRepository.java`.
  - **Merge:** I merged `origin/develop` into the branch with `git merge --no-ff`. I did not rebase or force-push. The merge commit is `2c97758` "Merge origin/develop into factory/009-add-the-model-registry".
  - **Conflict resolution:** `ModelVersionRepository` keeps this branch's `findAllByOrderByTrainedAtDesc`, `findByStatus` and `findFirstByStatusOrderByTrainedAtDesc`, plus develop's `findFirstByVersion` with its comment. `DecisionPipeline` uses develop's method.
  - **Merged without conflicts:** AGENTS.md has both the **Models** and **Decisions** bullets.
  - **Cross-PR check:** `TransactionIngestionTests` inserts `model_version` rows that decisions reference, and this branch's tests run `DELETE FROM model_version`. Each of those test classes declares its own `@DynamicPropertySource`, so they run in separate Spring contexts with separate Postgres containers and do not interfere. The passing suite confirms this.
  - **Gate:** the first run failed only because the Postgres test container timed out at startup (environment). The rerun with no code change passed: 167 tests, 0 failures.
  - **Push:** pushed `2c97758` as a normal fast-forward. PR #36 now reports `MERGEABLE`.
