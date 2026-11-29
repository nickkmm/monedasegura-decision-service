# Model registry, manual activation and scoring model sync

> Issue #15: Add the model registry, manual activation and scoring model sync

## Summary
- Adds `GET /models` (`MODEL_READ`) and `POST /models/{modelId}/activate` (`MODEL_TRAIN`) on top of the existing `model_version` entity. No migration is needed.
- Adds `scoring.ScoringModelClient` with typed results for `/health`, `PUT /active-model` and `POST /retrain`. Nothing calls `retrain` in this task.
- Activation calls the scoring-service first. Only after it answers 200 does one transaction flip the candidate to ACTIVE and the previous ACTIVE to RETIRED.
- `ModelSync` checks `/health` at startup and every 30 s and re-sends the ACTIVE version when the scoring-service serves a different one. It records the result in a `ScoringHealth` bean.
- Tests stub the scoring-service with a JDK `HttpServer` and get users from `TestAuth`. AGENTS.md gets a short **Models** note.

## Context
- **Contracts** (read-only, in `<main checkout>/../monedasegura-infra/docs/`):
  - `api/decision-api.yaml`: `/models` (GET, `MODEL_READ`, "newest first"), `/models/{modelId}/activate` (POST, `MODEL_TRAIN`, 200/401/403/404/409), and the `ModelVersion` and `UserRef` schemas. `ModelVersion.metrics` requires `prAuc, precision, recall, featureImportance`. `qualityGate` is optional, with shape `{passed, checks:[{name, passed, detail}]}`. `trainedBy` is a `UserRef` or `null`. `algorithm` is `LIGHTGBM`.
  - `api/scoring-api.yaml`:
    - `GET /health`: no auth, returns `{status: UP|DEGRADED, activeModel: string|null}`.
    - `PUT /active-model`: body `{version, artifactUri, sha256}`. It answers 200 `ActiveModel {version, loadedAt}`, 401, 404 (no file) or 422 (SHA mismatch), and the previous model keeps serving on failure.
    - `POST /retrain`: body `RetrainRequest {version, trigger, rows:[TrainingRow {features, label}], validationFraction?, randomSeed?}`. It answers 201 `TrainedModel {version, algorithm, artifactUri, sha256, featureSchemaVersion, metrics: Metrics, trainedAt}`, 409 (version exists) or 422 (not enough rows). Errors are RFC 9457 `Problem {title, status, detail?}`.
  - `model.md` §2: `metrics_json` holds the scoring `Metrics` plus `qualityGate`, and there is exactly one `ACTIVE`. §8 covers activation and the restart re-sync.
- **Existing code** (worktree `src/main/java/com/monedasegura/decision/`):
  - `model/ModelVersion.java` is the JPA entity for `model_version`. It has `trainedBy` (LAZY `AppUser`), `version`, `trigger`, `algorithm`, `metricsJson` (`Map<String,Object>`, jsonb), `artifactUri`, `artifactSha256`, `status` and `trainedAt`. `model/ModelStatus`, `model/ModelTrigger` and `model/ModelVersionRepository` (bare `JpaRepository`) also exist. The table is in `db/migration/V1__schema.sql`. It has no unique index on ACTIVE.
  - `scoring/ScoringClient.java` builds a `RestClient` on a JDK `HttpClient`: HTTP/1.1, `connectTimeout`, `JdkClientHttpRequestFactory.setReadTimeout`, and an `X-Service-Token` default header taken from `ScoringProperties.token()`. It never throws and returns the sealed `ScoreOutcome`. `scoring/ScoringProperties.java` (`scoring.*` in `application.yml`) holds `baseUrl`, `token`, `scoreTimeout`, `connectTimeout` and `breaker`. `scoring/ScoringConfiguration.java` declares the scoring beans. `scoring/ScoringStatus.java` is the existing pattern for a small state bean.
  - The `web` package handles errors. `ConflictException` and `NotFoundException` become problem+json 409/404 with the exception message as `detail` (`web/ApiExceptionHandler.java`).
  - `rbac/UserAdminController.java` shows the controller pattern, with `@PreAuthorize("hasAuthority('...')")`. `rbac/UserResponse.java` shows the response-record pattern. No `UserRef` record exists yet.
  - The seed `db/migration/V2__seed_rbac_and_rules.sql` grants `MODEL_READ` to ANALYST, RISK_LEAD, DATA_SCIENTIST and AUDITOR, and `MODEL_TRAIN` to DATA_SCIENTIST only.
  - `spring.jpa.open-in-view` is `false`, so mapping a LAZY `trainedBy` has to happen inside a transaction or use a fetch join.
  - Nothing in the codebase enables scheduling yet (no `@EnableScheduling`).
- **Tests**:
  - `src/test/java/com/monedasegura/decision/scoring/ScoringClientTests.java` contains the JDK `HttpServer` stub pattern.
  - `rbac/TestAuth.java` (`@Import(TestAuth.class)`, `createUser(RoleCode...)`, `.authorization()`) provides users and tokens.
  - `TestcontainersConfiguration` provides Postgres.
  - `rbac/UserAdminControllerTests.java` shows the MockMvc integration-test pattern.
  - `src/test/resources/config/application.yml` holds the test-only properties.

## Requirements
1. **Scoring model client.** Add `scoring.ScoringModelClient`, declared as a bean in `ScoringConfiguration`.
   - It uses the same `baseUrl`, the `X-Service-Token` header from `ScoringProperties`, HTTP/1.1 and `connectTimeout` as `ScoringClient`. It does not go through the circuit breaker.
   - It never throws. Every method returns a typed result:
     - `health()` sends `GET /health` with a 5 s read timeout. It returns success with `status` (`UP` or `DEGRADED`) and `activeModel` (nullable), or a failure.
     - `setActiveModel(String version, String artifactUri, String sha256)` sends `PUT /active-model` with exactly `{version, artifactUri, sha256}` and a 30 s read timeout. It returns success (the `ActiveModel` version) or a failure with a reason (`NOT_FOUND` for 404, `SHA_MISMATCH` for 422, `ERROR` for any other status or connection error, `TIMEOUT`) and a `detail` string. `detail` is the problem's `detail` when present, otherwise its `title`, otherwise the HTTP status.
     - `retrain(RetrainRequest)` sends `POST /retrain` with a 120 s read timeout. It maps 201 to a `Trained` result carrying a `TrainedModel` record (with a nested `Metrics` record, where `rocAuc` is nullable), 409 to `VersionExists(detail)`, 422 to `Rejected(detail)`, and 5xx, timeout or connection error to `Unavailable(reason, detail)`.
   - Add the records `RetrainRequest`, `TrainingRow` (`FeatureVector features, int label`), `TrainedModel` and `Metrics` to the `scoring` package with contract field names.
   - A package-private constructor that takes the three timeouts lets tests use short ones. The public or bean constructor uses 5 s, 30 s and 120 s.
   - Logs never include the token.
2. **Health snapshot.** Add a `scoring.ScoringHealth` bean that holds the last health check: `status`, `activeModel` and `checkedAt` (an `Instant`).
   - Before the first check it reports "not checked yet" (`checkedAt` null).
   - A failed health call records status `UNREACHABLE`, `activeModel` null and the time of the check.
   - It is thread-safe, for example a single `AtomicReference` to an immutable snapshot record.
3. **Registry list.** `GET /models` with `@PreAuthorize("hasAuthority('MODEL_READ')")` returns a JSON array of every `model_version` row, ordered by `trained_at` descending.
   - Each element is a `ModelVersionResponse` record matching the contract `ModelVersion`: `id`, `version`, `algorithm`, `trigger`, `trainedBy`, `status`, `metrics` and `trainedAt` (ISO 8601), plus `qualityGate` when stored.
   - `trainedBy` is an `rbac.UserRef(id, fullName)` record, or JSON `null` when `trained_by_id` is null. The key is always present.
   - `metrics` always has `prAuc`, `precision`, `recall` and `featureImportance` (an object of feature name to number), plus `rocAuc`, `rows` and `positives` when they are in `metrics_json`.
   - `qualityGate` `{passed, checks:[{name, passed, detail}]}` is taken from `metrics_json.qualityGate`. The key is omitted when `metrics_json` has no `qualityGate`.
   - The mapping runs in a read-only transaction, or uses a fetch join, so the LAZY `trainedBy` loads with open-in-view off.
4. **Activation service.** Add `model.ModelActivationService.activate(UUID modelVersionId)`, which returns the activated `ModelVersionResponse`:
   - An unknown id throws `NotFoundException`.
   - A row whose status is not `CANDIDATE` throws `ConflictException` without calling the scoring-service.
   - Otherwise it calls `setActiveModel(row.version, row.artifactUri, row.artifactSha256)` outside any database transaction.
   - If that fails, nothing in the database changes. It throws `ConflictException` with a detail that names the version and includes the scoring failure detail, for example `"The scoring-service could not load v4: <detail>"`.
   - On success, a single database transaction does three things. It re-reads the candidate and throws `ConflictException` if it is no longer `CANDIDATE`. It sets every other `ACTIVE` row to `RETIRED`. It sets the candidate to `ACTIVE`. Exactly one `ACTIVE` remains.
5. **Activation endpoint.** `POST /models/{modelId}/activate` with `@PreAuthorize("hasAuthority('MODEL_TRAIN')")` delegates to the service and returns 200 with the `ModelVersionResponse`. It returns 404 for an unknown id and 409 as described in requirement 4, both as problem+json through the existing `web` exceptions.
6. **Model sync.** Add `model.ModelSync` with a public `sync()` method. It never throws, and catches and logs every failure.
   - It calls `health()` and stores the result in `ScoringHealth`.
   - If the health call succeeded, an `ACTIVE` row exists, and `activeModel` is not equal to that row's `version` (including when it is null), it calls `setActiveModel` with that row's version, URI and SHA-256. It logs a failure at warn level.
   - It does nothing more when there is no `ACTIVE` row or the versions match.
7. **Scheduling.** A scheduled trigger runs `ModelSync.sync()` with `@Scheduled(fixedDelay = 30 s, initialDelay = 0)`, so it runs once at startup and then every 30 s.
   - The trigger and `@EnableScheduling` exist only when `scoring.model-sync.enabled=true`. The `ModelSync` and `ScoringHealth` beans exist either way.
   - `src/main/resources/application.yml` sets `scoring.model-sync.enabled: true`.
   - `src/test/resources/config/application.yml` sets it to `false`.
8. **Repository.** Add only the query methods the code needs to `ModelVersionRepository`, for example `findAllByOrderByTrainedAtDesc()` and `findByStatus(ModelStatus)`. Do not add a migration.
9. **Tests.**
   - `model/ModelRegistryTests` (SpringBootTest + MockMvc + `TestcontainersConfiguration` + `TestAuth`, with `scoring.base-url` pointed at a JDK `HttpServer` stub through `@DynamicPropertySource`) covers acceptance criteria 1 to 4.
   - `model/ModelSyncTests` covers criteria 5 and 6.
   - `scoring/ScoringModelClientTests` (plain unit test with a stub, like `ScoringClientTests`) covers criteria 7 and 8.
   - Tests that insert `model_version` rows delete all `model_version` rows in `@BeforeEach`, so "exactly one ACTIVE" can be asserted.
10. **Docs.** Add a **Models** bullet to the "This repo" section of `AGENTS.md`, next to the **Scoring** bullet. It names `ScoringModelClient` (never throws, typed results), `ModelActivationService.activate` as the only way to change which version is ACTIVE, `ScoringHealth` as the last `/health` snapshot, and `scoring.model-sync.enabled` (off in tests; call `ModelSync.sync()` directly).

## Acceptance criteria
1. **Registry list.** With three seeded rows (v1 RETIRED, v2 ACTIVE, v3 CANDIDATE, with increasing `trained_at`; v3 has `qualityGate` and a `trainedBy` user; v2 has neither):
   - An ANALYST token on `GET /api/v1/models` returns 200 with versions in the order `v3, v2, v1`.
   - v3 shows `metrics.prAuc`, `metrics.featureImportance` (a feature-name map), `qualityGate.passed`, `qualityGate.checks[0].name`, and `trainedBy.id` and `trainedBy.fullName`.
   - v2 has `trainedBy: null` and no `qualityGate` key.
   - An AUDITOR token also gets 200.
   - A user with no roles (no `MODEL_READ`) gets 403 `application/problem+json`.
   - Verify with `ModelRegistryTests`.
2. **Activation succeeds.** With the stub's `PUT /active-model` answering 200, a DATA_SCIENTIST calling `POST /api/v1/models/{v3 id}/activate` gets 200 with `status: "ACTIVE"`.
   - The stub received exactly one `PUT /active-model` with a JSON body whose keys are exactly `version`, `artifactUri` and `sha256`, equal to v3's row, and with the `X-Service-Token` header.
   - In the database, v3 is ACTIVE, v2 is RETIRED, and `SELECT count(*) FROM model_version WHERE status='ACTIVE'` is 1.
   - Verify with `ModelRegistryTests`.
3. **Activation rejected.**
   - An ANALYST (has `MODEL_READ` but not `MODEL_TRAIN`) calling activate gets 403, and the stub receives no PUT.
   - Activating the ACTIVE row or a RETIRED row returns 409 problem+json, and the stub receives no PUT.
   - An unknown UUID returns 404 problem+json.
   - Verify with `ModelRegistryTests`.
4. **Scoring failure.** With the stub answering `PUT /active-model` with 422 and a problem body whose `detail` is `"sha256 mismatch"`, activating the v3 CANDIDATE returns 409 problem+json, and its `detail` contains `sha256 mismatch`. Afterwards v3 is still CANDIDATE and v2 is still ACTIVE in the database. Verify with `ModelRegistryTests`.
5. **Model sync.** The stub's `GET /health` returns `{"status":"DEGRADED","activeModel":null}` and the database has ACTIVE `v2`.
   - Calling `ModelSync.sync()` makes the stub receive exactly one `PUT /active-model` with v2's version, URI and SHA-256. `ScoringHealth` then reports `DEGRADED`, a null `activeModel` and a non-null `checkedAt`.
   - The stub is then switched to `{"status":"UP","activeModel":"v2"}`. Calling `sync()` again sends no further PUT (the total is still 1), and `ScoringHealth` reports `UP`/`v2`.
   - With the stub stopped, `sync()` does not throw and `ScoringHealth` reports `UNREACHABLE`.
   - Verify with `ModelSyncTests`.
6. **Scheduling.**
   - With the default test configuration, the context contains no scheduled model-sync trigger bean.
   - A test context with `scoring.model-sync.enabled=true` and the stub as base URL receives a `GET /health` within 5 s of startup, without calling `sync()`.
   - Verify with `ModelSyncTests`.
7. **`setActiveModel` mapping.** Against the stub, 200 maps to success, 404 to `NOT_FOUND`, 422 to `SHA_MISMATCH` (carrying the problem detail), 500 to `ERROR`, and a response slower than the short test timeout to `TIMEOUT`. `health()` with `activeModel: null` returns a null `activeModel`. No call throws. Verify with `ScoringModelClientTests`.
8. **`retrain` mapping.** Against the stub, 201 with a `TrainedModel` body maps to `Trained` with `version`, `sha256`, `metrics.prAuc` and `metrics.featureImportance` populated. 409 maps to `VersionExists`, 422 to `Rejected`, and 503 to `Unavailable`. The request body has `version`, `trigger` and `rows[0].features`/`rows[0].label`. Verify with `ScoringModelClientTests`.
9. **Config and docs.**
   - `src/main/resources/application.yml` contains `model-sync:` with `enabled: true` under `scoring:`.
   - `src/test/resources/config/application.yml` sets it to `false`.
   - `AGENTS.md` contains a **Models** bullet that names `ScoringModelClient`, `ModelActivationService`, `ScoringHealth` and `scoring.model-sync.enabled`.

## Out of scope
- Training and the quality gate: computing `qualityGate`, the 02:00 retraining job, choosing version names, and calling `retrain` from anywhere.
- `POST /models/retrain`.
- `GET /active-model` and `GET /models/{version}` of the scoring-service.
- Uploading or reading model files.
- Drift detection.
- Any consumer of `ScoringHealth` (re-evaluator, dashboard metrics or alerts).
- Any Flyway migration, including a unique partial index on ACTIVE.
- Putting `ScoringModelClient` behind the circuit breaker, or changing `ScoringClient`/`ScoringProperties` behaviour.
- Changing `ScoringProperties`' constructor, which `ScoringClientTests` uses.
- Pagination of `/models`: the contract returns a plain array.
- Editing anything in `../monedasegura-infra`, and touching `factory/checks.sh` or `factory/config.json`.

## Assumptions
- `ScoringModelClient` bypasses the circuit breaker. The breaker protects the `/score` critical path, and admin and sync calls should not trip it or be blocked by it.
- `health()` uses a hard-coded 5 s read timeout, and the 30 s and 120 s timeouts are also constants, not new properties. The issue only fixes the latter two, and the rule is no new options.
- A failed health check is stored in `ScoringHealth` as `UNREACHABLE`, so that future consumers can tell "down" from "never checked". The contract enum has only UP/DEGRADED, and this value is internal only.
- The scoring call happens outside the DB transaction, and the transaction re-checks `CANDIDATE` and retires every other ACTIVE row. This avoids holding a connection for up to 30 s while still leaving exactly one ACTIVE. Locking against two concurrent activations is not added; with READ COMMITTED a race could still leave two ACTIVE rows, which is accepted for an MVP admin action done by a DATA_SCIENTIST.
- If the scoring-service accepts the PUT but the database transaction then fails, the scoring-service serves the new version until the next `ModelSync` run re-sends the DB's ACTIVE row. This is self-healing within 30 s.
- The response DTO is named `ModelVersionResponse` because the entity already holds the name `ModelVersion`, following `UserResponse`. `UserRef` goes in `rbac` because it describes a user and later modules (cases, rules) will reuse it.
- Sync is on by default in `application.yml`, because the restart re-sync in `model.md` §8 must happen in the real stack.
- Sync tests call `ModelSync.sync()` directly with scheduling disabled, which keeps PUT counts deterministic. A separate small context checks that the enabled scheduler really fires at startup.
