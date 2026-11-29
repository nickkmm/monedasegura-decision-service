STATUS: READY

# Build: POST /transactions decision path and GET /transactions/{id}

## Summary
- Adds `decision.DecisionPipeline.submit`, which runs in this order: idempotency (replay or 422), customer (404), device registration, features, score through the breaker (degraded on `Unavailable`), rules, then one `@Transactional` write in `DecisionWriter`.
- Adds `POST /transactions` (`SIMULATOR_RUN`, `Idempotency-Key` of 8 to 64 characters, 201 or 200 on replay) and `GET /transactions/{transactionId}` (`CASE_READ`, masked customer). `scenario` is returned only with `DASHBOARD_READ`.
- `TransactionCommittedEvent` and `DecisionCommittedEvent` are published inside the write transaction, so AFTER_COMMIT listeners see them only after a commit.
- Adds `customer.CustomerMasker`. `Transaction` ids are now assigned up front, with no migration.
- Round 1: everything new. `./mvnw -B verify` passes: 148 tests, including 13 in `TransactionIngestionTests` and 4 in `CustomerMaskerTests`.

## Changes
- `transaction/Transaction.java`: `@GeneratedValue` removed. `setId` and a `@PrePersist` that assigns a random UUID when the id is missing were added, so existing `repository.save(new Transaction())` callers keep working.
- `decision/DecisionPipeline.java` (new): the critical path. It truncates `occurredAt` (default `Instant.now()`) and `decidedAt` to microseconds, the Postgres precision. The model version is looked up with `findFirstByVersion`. A `DataIntegrityViolationException` from the write (a concurrent duplicate key) reloads the key and returns a replay.
- `decision/DecisionWriter.java` (new): the separate `@Transactional` bean. It `persist`s the transaction (assigned id, no merge SELECT) and sets `latency_ms` from `System.nanoTime()` before queuing the decision insert. It then stores the decision, one hit per `RuleHitResult` and an OPEN, unassigned case for REVIEW/BLOCK, and publishes both events.
- `decision/TransactionQueries.java` (new): read-only. It handles the replay comparison (customer, fingerprint, type, amount, lat/lon, category, counterparty, and `occurredAt` when given) and builds `TransactionResult` and `TransactionDetail`, with ORIGINAL first and then REEVALUATION by `decided_at`.
- `decision/TransactionCommand`, `Submission`, `TransactionCommittedEvent`, `DecisionCommittedEvent`, `DecisionResponse`, `RuleHitResponse` (new records).
- `transaction/TransactionController.java` (new): both endpoints. The header is validated with `@Size(min = 8, max = 64)`. `scenario` is stripped when the caller lacks `DASHBOARD_READ`.
- `transaction/TransactionInput` (validated contract input; amount is a `BigDecimal` with `@Digits(integer = 12, fraction = 0)`), `TransactionResponse` (amount as `long`; `scenario`/`category`/`counterparty` are omitted when null), `TransactionResult`, `TransactionDetail` (new).
- `customer/CustomerMasker`, `CustomerResponse`, `DeviceRegistry` (new). `DeviceRegistry` finds a device by fingerprint or registers it, and reloads on a concurrent unique violation.
- Repository finders: `DeviceRepository.findByFingerprint`, `DecisionRepository.findFirstByTransactionIdAndKind` / `findByTransactionIdOrderByDecidedAtAsc`, `DecisionRuleHitRepository.findWithRuleByDecisionId` (fetches the rule, ordered by code and version), `FraudCaseRepository.findByDecisionId`, `ModelVersionRepository.findFirstByVersion`.
- Tests: `transaction/TransactionIngestionTests.java` and `customer/CustomerMaskerTests.java` (new).
- `AGENTS.md`: the **Decisions** bullet.

## Acceptance criteria
1. [x] BLOCK path: `blockPathStoresTheTransactionDecisionHitsAndCase` passes. It checks 201, BLOCK, score 0.95, modelVersion v1, not degraded, ORIGINAL, a non-null caseId, 5 hits (the seed codes, each with the 6 keys), 19 feature names, latencyMs < 500, source SIMULATOR and an integer amount. The SQL checks find 1 transaction, 1 decision (19 jsonb keys, latency_ms < 500), 5 hits and 1 OPEN case with `assigned_to_id IS NULL`.
2. [x] Replay: `replayReturnsTheStoredResultAndADifferentBodyIs422` passes. The second POST returns 200 with a JSON tree equal to the first response, and the counts are unchanged. A changed amount returns 422 `application/problem+json`, the counts are unchanged and the stored amount is still 250000.
3. [x] Degraded: `unavailableScoringDecidesWithRulesOnly` passes. With the stub answering 503 and 50,000 COP: 201, degraded true, score/modelVersion null, APPROVE, caseId null, and `model_version_id IS NULL` in SQL.
4. [x] Errors and BALANCE_QUERY: `balanceQueryIsStoredButNotDecided` (201, `decision: null`, 1 transaction row, 0 decisions), `unknownCustomerIs404AndStoresNothing` (404 problem+json, no row) and `missingOrShortIdempotencyKeyIs400` (missing key and a 7-character key both give 400 problem+json) all pass. `invalidBodyIs400` also passes.
5. [x] Devices: `anUnseenFingerprintRegistersOneDevice` passes. The first POST creates a device row with os ANDROID and `first_seen_at` = occurredAt, and returns `is_new_device = true`. The second POST, 10 minutes later with a new key, returns `is_new_device = false`, and there is still 1 device row.
6. [x] Masking and visibility: `detailMasksTheCustomerAndShowsTheScenarioOnlyWithDashboardRead` passes. ADMIN gets 200 with "María F*** G***" and "****4821", only the 5 customer keys, and no full name, document, `fullName` or `documentNumber` in the body. `decisions[0]` is the ORIGINAL decision and `scenario` is NORMAL. A token from `JwtTokenIssuer.issue` with only `CASE_READ` gets 200 without a `scenario` key. `detailOfAnUnknownTransactionIs404`, `detailWithoutCaseReadIs403` (user with no roles) and `submitWithoutSimulatorRunIs403AndStoresNothing` (ANALYST) pass.
7. [x] Events: `eventsArePublishedAfterCommitOnlyForStoredRows` passes. The recorder is a test-only `@TransactionalEventListener(AFTER_COMMIT)` bean. A decided POST records 1 TransactionCommittedEvent and 1 DecisionCommittedEvent with the stored ids. BALANCE_QUERY adds one TransactionCommittedEvent and no DecisionCommittedEvent. A replay and a 422 add nothing. The replay test also checks that no events are added.
8. [x] Masker: `CustomerMaskerTests` passes (4 tests: the three-word name, a single word, extra spaces collapsed, and "1144094821" becoming "****4821").
9. [x] Docs: `AGENTS.md` has the **Decisions** bullet naming `decision.DecisionPipeline.submit`, `customer.CustomerMasker`, `TransactionCommittedEvent`, `DecisionCommittedEvent` and `@TransactionalEventListener(phase = AFTER_COMMIT)`.

## Validation
- `./mvnw -B -q test -Dtest='TransactionIngestionTests,CustomerMaskerTests'`: passed (13 + 4 tests).
- `bash <main checkout>/factory/checks.sh` (`./mvnw -B verify`) from the worktree: BUILD SUCCESS, 148 tests, 0 failures.
- I grepped the full test log for the seeded name and document: 0 hits.

## Log
### Round 1
- Read the spec, the contract (`decision-api.yaml` /transactions and schemas) and `model.md` §5 and §9. I then implemented the pipeline, the writer, the queries, the controller, the DTOs, the masker, the device registry and the repository finders, and changed `Transaction` to an assigned id.
- Added `TransactionIngestionTests`. It uses a JDK `HttpServer` scoring stub through `@DynamicPropertySource`, with a 5 s score timeout and a breaker window and minimum of 1000 so it never opens. A one-time warm-up submission keeps JVM class loading out of the latency assertions. I also added `CustomerMaskerTests`.
- Added the AGENTS.md bullet, committed in 3 commits, pushed, and opened draft PR #37 against `develop`.
- Did not change `scenario` visibility per role. As the spec's assumption says, every seeded role with `CASE_READ` also has `DASHBOARD_READ`, so the hidden `scenario` is tested with a token that carries only `CASE_READ`.
