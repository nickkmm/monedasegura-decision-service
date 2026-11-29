# POST /transactions decision path and GET /transactions/{id}

> Issue #13: Implement POST /transactions: the decision path end to end

## Summary
- Adds `decision.DecisionPipeline.submit`, the critical path. It runs idempotency, customer and device lookup, features, the score through the breaker, rules and the verdict, then does one transactional write, then publishes events after commit.
- Adds `POST /transactions` (`SIMULATOR_RUN`) and `GET /transactions/{transactionId}` (`CASE_READ`), plus `customer.CustomerMasker` for the masked customer.
- Reuses what is already in `develop`: `FeatureService`, `RuleEvaluator`, `ScoringClient`, the V1 entities and repositories, and the `web` exceptions. No migration is needed.
- One conflict found: with the seeded roles, every role that has `CASE_READ` also has `DASHBOARD_READ`, so an ANALYST does see `scenario`. The docs win, so the "hidden" test uses a token that carries only `CASE_READ` (see Assumptions).

## Context
Shared spec: `<main checkout>/../monedasegura-infra/docs/`. The relevant parts are `api/decision-api.yaml` (`/transactions` lines 97 to 151, `IdempotencyKey` parameter, the `Customer`, `TransactionInput`, `Transaction`, `RuleHit`, `Decision`, `TransactionResult` and `TransactionDetail` schemas, lines 903 to 994), `model.md` §2 (`transaction`, `decision`), §5 (verdict), §7 (cases), §9 (duplicates), `features.md` "Write order" and `architecture.md` "How to read it" (decision path). All paths below are under `src/main/java/com/monedasegura/decision/` unless they say otherwise.

What already exists:
- **Features.** `feature/FeatureService.compute(FeatureInput)` is read-only and returns a `FeatureVector` with exactly the 19 catalog names. `FeatureVector` serializes as a flat map through `@JsonValue asMap()`. `FeatureInput` takes `customerId, deviceId, type, category, amount (BigDecimal), latitude, longitude, counterparty, occurredAt, excludeTransactionId`. `ProfileFeatures` computes `is_new_device` from earlier `transaction`/`session_event` rows of this customer on this device, so a freshly inserted `device` row still yields `true`. It throws `IllegalArgumentException` for an unknown customer, so the customer check must run first.
- **Rules.** `rule/RuleEvaluator.evaluate(FeatureVector, Double score)` returns `Evaluation(verdict, hits)`. Each `RuleHitResult` carries `ruleVersionId, ruleId, ruleCode, version, action, matched, shadow`, one per ACTIVE/SHADOW version. A null score never matches. V2 seeds 5 ACTIVE rules: `SCORE_BLOCK` (score >= 0.9, BLOCK), `SCORE_REVIEW` (>= 0.6, REVIEW), `VELOCITY_1H`, `HIGH_AMOUNT_NEW_DEVICE` (amount >= 3,000,000 and new device, REVIEW) and `ATO_FAILED_LOGINS`.
- **Scoring.** `scoring/ScoringClient.score(UUID transactionId, FeatureVector)` never throws. It returns `ScoreOutcome.Scored(score, modelVersion, latencyMs)` or `Unavailable(reason)`, a 503 gives `NO_MODEL`, and a circuit breaker sits in front. Properties are `scoring.base-url`, `scoring.score-timeout` (150ms), `scoring.connect-timeout` and `scoring.breaker.*` (`main/resources/application.yml`). `ScoringClientTests` shows the JDK `HttpServer` stub. The client needs the **transaction id before the row is stored**.
- **Entities and repositories.**
  - `transaction/Transaction` + `TransactionRepository.findByIdempotencyKey`. The id is `@GeneratedValue(strategy = UUID)`. The DB column also has `DEFAULT gen_random_uuid()`.
  - `decision/Decision` (`featuresJson` is a `Map<String,Object>` jsonb, `latencyMs` is an int, `score` is `BigDecimal` numeric(5,4)), plus `DecisionRepository`, `DecisionRuleHit` and `DecisionRuleHitRepository`.
  - `cases/FraudCase` + `FraudCaseRepository`.
  - `customer/Customer`, `Device`, `DeviceOs`, `CustomerRepository` and `DeviceRepository`.
  - `model/ModelVersion` + `ModelVersionRepository`.
  - Enums: `Scenario`, `TransactionSource`, `TransactionType`, `DecisionKind`, `Verdict`, `CaseStatus`.
- **Schema (V1).** `transaction.idempotency_key` is UNIQUE. `device.fingerprint` is UNIQUE. `transaction` has a CHECK `device_id IS NOT NULL OR source = 'SEED_DATASET'`. `fraud_case.decision_id` is UNIQUE. `model_version.version` is **not** unique.
- **Web.**
  - `web/ApiExceptionHandler` maps `NotFoundException` to 404, `IdempotencyKeyReusedException` to 422 and `AccessDeniedException` to 403, all as problem+json.
  - Bean-validation errors are 400 with an `errors` array. A missing header is 400 through `ResponseEntityExceptionHandler`.
  - Controllers follow `rbac/UserAdminController` (`@PreAuthorize("hasAuthority('...')")`, `@Valid @RequestBody`).
- **Auth.** `security/SecurityConfiguration` maps the JWT `permissions` claim straight to authorities. Tests use `rbac.TestAuth` (`createUser(RoleCode...)`, `bearer(userId)`). `security.JwtTokenIssuer.issue(UserResponse)` mints a token from any `UserResponse(id, fullName, email, active, roles, permissions)`.
- **Tests.** `TestcontainersConfiguration` (Postgres `postgres:16.6-alpine`) and `test/resources/config/application.yml`. `feature/FeatureControllerTests` shows the MockMvc pattern.
- **What does not exist yet.** `DecisionPipeline`, any `transaction` controller or DTOs, `CustomerMasker`, the events, and the repository finders for decisions by transaction, hits by decision, cases by decision, model version by version string and device by fingerprint.

## Requirements
1. **Command and result types.**
   - `decision.TransactionCommand` holds the `TransactionInput` fields plus `TransactionSource source` and `Scenario scenario`.
   - `DecisionPipeline.submit(TransactionCommand cmd, String idempotencyKey)` returns a value with the `TransactionResult` and `boolean replay`. The builder picks the record name. It must be a public Spring bean that the simulator task can call.
2. **Idempotency first.**
   - `submit` first looks up `transaction.idempotency_key`.
   - If a row exists, compare it with the command on `customerId`, `deviceFingerprint` (through the stored device), `type`, `amount`, `latitude`, `longitude`, `category`, `counterparty`, and `occurredAt` only when the command gives one.
   - If they are equal, return the stored transaction and its ORIGINAL decision (rebuilt from the database) with `replay = true`. Nothing is evaluated, scored, stored or published.
   - If they differ, throw `IdempotencyKeyReusedException`. That gives 422 and nothing is stored.
   - If the insert fails on the `idempotency_key` unique constraint (a concurrent duplicate), roll back, reload by key and return the stored result as a replay (same comparison) with no events.
3. **Customer and device.**
   - An unknown `customerId` throws `NotFoundException` (404) before anything is written.
   - Look the device up by `fingerprint`. If it is unknown, insert a `device` with `os = deviceOs` (nullable) and `first_seen_at = occurredAt`. A concurrent insert of the same fingerprint must reload the existing row instead of failing.
   - `occurredAt` defaults to the server time (`Instant.now()`) when absent.
4. **Features.** Call `FeatureService.compute` with the resolved `deviceId` and `excludeTransactionId = null` before any `transaction`/`decision` row is written.
5. **BALANCE_QUERY.** Store only the `transaction` row: no scoring, no rule evaluation, no decision, no case. The result has `decision = null`.
6. **Scoring.**
   - Otherwise call `ScoringClient.score(transactionId, features)`, where `transactionId` is the id the stored transaction will have. The builder may change `Transaction`'s id generation so the pipeline assigns the UUID up front. No migration is needed: the column is a plain uuid.
   - `Scored` sets the score, and the `model_version` id is looked up by `modelVersion` in `model_version.version` (null if no row; the first match if several).
   - `Unavailable` sets `degraded = true` with a null score and a null model version.
7. **Rules.** Call `RuleEvaluator.evaluate(features, score)`. The verdict is `Evaluation.verdict()`.
8. **One `@Transactional` write**, which must be a real Spring proxy call, not self-invocation. It stores:
   - The `transaction`: amount as COP with 0 decimals, `currency = COP`, the command's `source`/`scenario`, the idempotency key and `occurredAt`.
   - The `decision`: `kind = ORIGINAL`, the verdict, the score, the model version, `degraded`, `features_json` equal to `features.asMap()` (exactly 19 keys), `latency_ms` and `decided_at = now`.
   - One `decision_rule_hit` per `RuleHitResult`, with `matched`/`shadow`.
   - For REVIEW or BLOCK, one `fraud_case` with `status = OPEN`, `assigned_to = null` and `opened_at = now`.
9. **Latency.** `latency_ms` is measured with `System.nanoTime()` from the start of `submit` to just before the commit (after all inserts are flushed or queued, before the transaction ends).
10. **Events.**
    - Inside the write transaction, publish `decision.TransactionCommittedEvent` (transaction id, customer id, type, amount, counterparty, latitude, longitude, occurredAt) through `ApplicationEventPublisher` for every stored transaction, including BALANCE_QUERY.
    - When a decision was stored, also publish `decision.DecisionCommittedEvent` (decision id).
    - Both are records, so `@TransactionalEventListener(AFTER_COMMIT)` listeners see them only after commit.
    - No events on a replay, a 422 or a rollback. This task adds no production listener.
11. **`POST /transactions`** in the `transaction` package.
    - It requires `@PreAuthorize("hasAuthority('SIMULATOR_RUN')")`.
    - The `Idempotency-Key` header is required and must be 8 to 64 characters. Missing or out of range gives 400 problem+json.
    - The body is a validated `TransactionInput`:
      - Required: `customerId`, `deviceFingerprint` (max 64), `type`, `amount` (integer >= 0), `latitude` (-90..90) and `longitude` (-180..180).
      - Optional: `deviceOs` (ANDROID/IOS), `currency` (only `COP`), `category` (max 30, the column length), `counterparty` (max 120) and `occurredAt`.
      - Invalid input gives 400.
    - It always passes `source = SIMULATOR`, `scenario = NORMAL`.
    - It returns 201 on the first submit and 200 on a replay, with a `TransactionResult` body.
12. **`GET /transactions/{transactionId}`** requires `CASE_READ`.
    - It returns a `TransactionDetail`: `transaction`, `customer` (`id, maskedName, maskedDocument, homeCity, createdAt`) and `decisions`, with ORIGINAL first and then REEVALUATION ordered by `decided_at` ascending.
    - An unknown id gives 404 problem+json.
13. **Response shapes** match `decision-api.yaml` (camelCase).
    - `Transaction.amount` is an integer.
    - `Transaction.scenario` is present only when the caller's authorities include `DASHBOARD_READ`, and the key is absent otherwise (not `null`).
    - `Decision` contains:
      - `id`, `transactionId`, `kind`, `verdict`, `degraded`, `latencyMs` and `decidedAt`.
      - `score` and `modelVersion`: `score` is a number or null, and `modelVersion` is the version string or null.
      - `features`: the 19-key map.
      - `ruleHits`: each with `ruleId, ruleCode, version, action, matched, shadow`.
      - `caseId`: the case id or null.
    - Timestamps are ISO 8601 with offset.
14. **`customer.CustomerMasker`** is a reusable component or static helper.
    - `maskedName` keeps the first whitespace-separated word unchanged and turns every other word into its first character plus `***` ("María Fernanda Gómez" becomes "María F*** G***").
    - `maskedDocument` is `****` plus the last 4 characters of the document.
    - The full name and document number are never serialized in any response and never logged on the decision path. No log statement in the new code prints a `Customer`, its name or its document.
15. **Tests.** Add tests covering every acceptance criterion below:
    - `TransactionIngestionTests` (Testcontainers + MockMvc + `TestAuth`) with a JDK `HttpServer` scoring stub, wired with `@DynamicPropertySource` (`scoring.base-url` and a generous `scoring.score-timeout`). Keep the breaker from opening across tests, for example with a large `minimum-number-of-calls` in the test properties, so later tests are not degraded by earlier 503s.
    - A unit test `CustomerMaskerTests`.
16. **Docs.** In `AGENTS.md`, "This repo (monedasegura-decision-service)", add one bullet named **Decisions** that says three things:
    - A transaction is decided only through `decision.DecisionPipeline.submit`.
    - Customer personal data goes out only through `customer.CustomerMasker`.
    - Post-commit work listens to `TransactionCommittedEvent`/`DecisionCommittedEvent` with `@TransactionalEventListener(AFTER_COMMIT)`.

## Acceptance criteria
In every criterion, "the tests" means `./mvnw -B verify` running the named test class.

1. **BLOCK path.** `TransactionIngestionTests` seeds a customer and a `model_version` with `version = "v1"`, and the stub returns score 0.95 with `modelVersion: "v1"`. A POST by an ADMIN with a fresh 36-character key returns:
   - 201;
   - `decision.verdict = "BLOCK"`, `decision.score = 0.95`, `decision.modelVersion = "v1"`, `decision.degraded = false`, `decision.kind = "ORIGINAL"`;
   - a non-null `decision.caseId`;
   - `decision.ruleHits` with exactly 5 entries, one per seed rule code, each with `ruleId, ruleCode, version, action, matched, shadow`;
   - `decision.features` with exactly the 19 catalog names;
   - `decision.latencyMs` below 500;
   - `transaction.source = "SIMULATOR"` and `transaction.amount` as an integer.
   The test then asserts with SQL that exactly 1 `transaction`, 1 `decision` (with `features_json` holding 19 keys and `latency_ms` < 500), 5 `decision_rule_hit` and 1 `fraud_case` (`status = 'OPEN'`, `assigned_to_id IS NULL`) rows exist for that key.
2. **Replay.** The same key and body again returns 200, with a body equal to the first response (same transaction id, decision id and caseId), and the row counts are unchanged. The same key with a different `amount` returns 422 with `Content-Type: application/problem+json`, the counts are still unchanged, and the stored amount is the original one.
3. **Degraded.** With the stub answering 503, a POST of a small amount (for example 50,000 COP) returns 201 with `decision.degraded = true`, `decision.score = null`, `decision.modelVersion = null`, `decision.verdict = "APPROVE"` and `caseId = null`. The stored `decision.model_version_id` is NULL.
4. **Errors and BALANCE_QUERY.**
   - A `BALANCE_QUERY` POST returns 201 with `decision = null`. A `transaction` row exists and no `decision` row references it.
   - An unknown `customerId` returns 404 problem+json, and no transaction row exists for that key.
   - A missing `Idempotency-Key` returns 400 problem+json, and so does a 7-character key.
5. **Devices.** A POST with an unseen `deviceFingerprint` and `deviceOs: "ANDROID"` creates one `device` row with that fingerprint, `os = 'ANDROID'` and `first_seen_at` equal to `occurredAt`, and the response has `decision.features.is_new_device = true`. A second POST for the same customer and fingerprint, with a later `occurredAt` and a new key, has `is_new_device = false`, and there is still exactly one `device` row for that fingerprint.
6. **Masking and visibility.**
   - `GET /transactions/{id}` for the BLOCK transaction of criterion 1, by an ADMIN, returns 200 with:
     - `customer.maskedName = "María F*** G***"` and `customer.maskedDocument = "****4821"` for a customer seeded as "María Fernanda Gómez" with a document ending in `4821`;
     - no `fullName`/`documentNumber` key and no raw name or document anywhere in the body;
     - `decisions` with the ORIGINAL first;
     - `transaction.scenario = "NORMAL"`.
   - The same GET with a token whose `permissions` claim is only `CASE_READ` (minted with `JwtTokenIssuer.issue`) returns 200 without a `scenario` key.
   - An unknown id returns 404.
   - A GET by a user without `CASE_READ` (a token with no permissions) returns 403.
   - A POST by an ANALYST (no `SIMULATOR_RUN`) returns 403 and stores nothing.
7. **Events.** A test-only `@TransactionalEventListener(phase = AFTER_COMMIT)` bean records the events.
   - After a first decided POST it holds exactly one `TransactionCommittedEvent` (with the stored transaction id) and one `DecisionCommittedEvent` (with the stored decision id).
   - After a BALANCE_QUERY POST it holds one more `TransactionCommittedEvent` and no new `DecisionCommittedEvent`.
   - After a replay and after a 422 it holds no new events.
8. **Masker unit test.** `CustomerMaskerTests` asserts:
   - "María Fernanda Gómez" becomes "María F*** G***";
   - a single-word name stays unchanged;
   - extra spaces between words are collapsed;
   - "1144094821" becomes "****4821".
9. **Docs.** `AGENTS.md` contains the new **Decisions** bullet naming `DecisionPipeline.submit`, `CustomerMasker` and the two events.

## Out of scope
- `/session-events`, the Redis feature cache and its update, Kafka publishing, any production listener for the two events, the simulator (`/simulator/runs`), the case queue and case endpoints, re-evaluation (REEVALUATION decisions are only read and ordered, never created), retraining, and any feature not in `features.md`.
- Any Flyway migration, and any edit to V1/V2 or to the `monedasegura-infra` docs.
- Changing `FeatureService`, `RuleEvaluator` or `ScoringClient` behaviour (adding repository finders is fine).
- Retries, extra configuration options, caching of the model-version lookup, and new roles or permissions.
- Editing `factory/checks.sh` or `factory/config.json`.

## Assumptions
- **`scenario` visibility follows the docs, not the issue's example.** The issue says an ANALYST token should not see `scenario`, but the seeded ANALYST (like every role with `CASE_READ`) has `DASHBOARD_READ`. So the omission is tested with a token carrying only `CASE_READ`. This is a product question, since perhaps ANALYST should not have `DASHBOARD_READ`: escalate if the role catalog should change.
- **Device registration happens before the features and commits on its own.** The issue orders it as step 2, and `ProfileFeatures` needs the device id. A later failure can leave a device row with no transaction, which is harmless.
- **The pipeline assigns the transaction id up front,** because `ScoringClient.score` needs the id before the row exists.
- **Model version lookup takes the first row with a matching `version` string.** `model_version.version` is not unique in V1.
- **Replay comparison.** `currency`, `deviceOs`, `source` and `scenario` are not compared, per the issue's field list. A null `category`/`counterparty` equals a stored null. Amounts compare by numeric value.
- **Masker details.** `maskedDocument` uses the last 4 characters even if they are not digits, and a document shorter than 4 characters returns `****` plus the whole document. Seed data is always longer.
- **The 403 test uses an ANALYST for POST.** It holds `CASE_READ` but not `SIMULATOR_RUN`.
