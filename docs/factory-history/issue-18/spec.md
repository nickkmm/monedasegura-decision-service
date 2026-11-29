# Publish decisions to Kafka and re-evaluate degraded decisions

> Issue #18: Publish decisions to Kafka and re-evaluate degraded decisions

## Summary
- Every committed decision (ORIGINAL and REEVALUATION) goes to the `decisions` topic after commit. The send runs on another thread, so a slow or dead broker never delays `POST /transactions`.
- A `@KafkaListener` and a 60 s `DegradedDecisionSweeper` both call `ReevaluationService.reevaluate(decisionId)`. It re-scores the stored `features_json` of a degraded ORIGINAL decision and stores a new `REEVALUATION` decision, with its rule hits and, if needed, a case.
- Re-evaluation is idempotent. A row lock on the original decision plus a check for an existing REEVALUATION makes redelivery and listener/sweeper races store at most one re-evaluation per transaction. The original row is never changed.
- Kafka Testcontainer (`apache/kafka:3.9.0`) added to the shared test config. New `DecisionPublishingTests` and `ReevaluationTests` cover issue criteria 1 to 4.
- Tests turn the listener and sweeper off by default (mirroring `scoring.model-sync.enabled`), so existing tests are not affected by background re-evaluation.

## Context
- **Write path.** `src/main/java/com/monedasegura/decision/decision/DecisionPipeline.java` decides a transaction: features, then `ScoringClient.score`, then `RuleEvaluator.evaluate(features, score)`.
  - If the outcome is not `ScoreOutcome.Scored`, it sets `degraded = true` and leaves `score` and `modelVersion` null.
  - It stores `featuresJson = features.asMap()` and `decidedAt = storedInstant(Instant.now())`. `storedInstant` is package-private static and truncates to microseconds.
  - It resolves the model with `ModelVersionRepository.findFirstByVersion(scored.modelVersion())`.
- **`DecisionWriter.write(...)`** (same package) is `@Transactional`. It persists the transaction, the decision, a `DecisionRuleHit` per `RuleHitResult`, and a `FraudCase` (OPEN, `openedAt = decidedAt`) when the verdict is not APPROVE. It then publishes `DecisionCommittedEvent(decisionId)` inside the transaction.
  - Nothing listens to `DecisionCommittedEvent` yet: no `@TransactionalEventListener` exists in main code.
  - AFTER_COMMIT listeners run synchronously on the committing thread, which here is the request thread, before `DecisionPipeline.submit` builds the response.
- **Entities and repositories.**
  - `decision/Decision.java` has the fields `kind` (`DecisionKind.ORIGINAL|REEVALUATION`), `verdict`, `score` (BigDecimal 5,4), `degraded`, `featuresJson` (Map, jsonb), `latencyMs`, `decidedAt`, `modelVersion` and `transaction`.
  - `decision/DecisionRepository.java` has `findFirstByTransactionIdAndKind` and `findByTransactionIdOrderByDecidedAtAsc`.
  - `cases/FraudCaseRepository.java` has `findByDecisionId`.
  - The schema (`V1__schema.sql`) already allows `kind = 'REEVALUATION'`. No migration is needed.
- **Feature vector.** `feature/FeatureVector.of(Map)` rebuilds a vector from a map that has exactly the catalog names, which is the content of `features_json`. `RuleEvaluator` compares any `Number` through `doubleValue()`, so JSON number types read back from jsonb are fine.
- **Scoring.**
  - `scoring/ScoringClient.score(UUID, FeatureVector)` never throws and returns `ScoreOutcome.Scored` or `Unavailable`.
  - `scoring/ScoringHealth.snapshot()` gives `status` (`"UP"`, `"DEGRADED"`, `ScoringHealth.UNREACHABLE` or null) and `activeModel`. It is updated only by `model/ModelSync`, which is scheduled by `model/ModelSyncScheduling`.
  - `ModelSyncScheduling` is `@EnableScheduling`, `@ConditionalOnBooleanProperty("scoring.model-sync.enabled")`, and tests turn it off in `src/test/resources/config/application.yml`.
- **Read path.** `decision/TransactionQueries.detail()` already returns the ORIGINAL first and the re-evaluations after it, each with its `caseId`, which is what `TransactionDetail.decisions` in `decision-api.yaml` requires. No change is needed.
- **Seed rules** (`V2__seed_rbac_and_rules.sql`): `SCORE_BLOCK` is `score >= 0.9` → BLOCK and `SCORE_REVIEW` is `score >= 0.6` → REVIEW.
- **Build and tests.**
  - `pom.xml` has no Kafka dependency yet.
  - `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java` has only the Postgres container (`@ServiceConnection`).
  - Scoring stubs exist in tests: `scoring/ScoringStub.java` and the private `StubScoringService` in `transaction/TransactionIngestionTests.java`. Both are JDK `HttpServer` stubs.
  - Users and tokens come from `rbac.TestAuth`.
- **Shared docs** (`<main checkout>/../monedasegura-infra/docs/`):
  - `architecture.md`, background flow A: reuse `features_json`, re-run only score and rules, skip a decision that already has a REEVALUATION.
  - `model.md` §2 `decision.kind`: a new row that never overwrites.
  - `model.md` §9, last bullet: at-least-once delivery, so skip if a REEVALUATION exists.
  - The `decisions` topic (3 partitions) is created by `kafka-init` in `docker-compose.yml`, with `KAFKA_AUTO_CREATE_TOPICS_ENABLE=false`.

## Requirements
1. **Dependencies.**
   - Add the Boot-managed Spring Kafka starter (`spring-boot-starter-kafka`) to `pom.xml`, with no explicit versions.
   - Add the Boot-managed Testcontainers Kafka module (`testcontainers-kafka`) and, if needed, the Boot Kafka test starter, in test scope.
2. **Configuration** in `src/main/resources/application.yml`, under `spring.kafka`:
   - Bootstrap servers come from `SPRING_KAFKA_BOOTSTRAP_SERVERS` through relaxed binding. No hard-coded host other than Boot's default.
   - Producer: String key serializer, JSON value serializer (Jackson 3, Boot-managed), `acks: all`, `properties.max.block.ms: 1000`.
   - Consumer: `group-id: decision-service-reevaluator`, `auto-offset-reset: earliest`, auto-commit off, and a JSON value deserializer that maps the value to `DecisionEvent`.
   - Listener: `ack-mode: record`, so the offset is committed only after the listener method returns.
   - Production code must not declare a `NewTopic` bean or otherwise create topics.
3. **`decision.DecisionEvent`**, a new record: `UUID decisionId, UUID transactionId, DecisionKind kind, Verdict verdict, Double score, boolean degraded, String modelVersion, Instant decidedAt`.
   - JSON is camelCase.
   - `modelVersion` is the version string (for example `v1`), or null. `score` is null when degraded.
4. **`decision.DecisionPublisher`**:
   - It has a `@TransactionalEventListener(phase = AFTER_COMMIT)` on `DecisionCommittedEvent`.
   - It hands the work to a separate executor: `@Async` with `@EnableAsync`, or an explicit `Executor`. The listener must return without touching Kafka. On that thread it loads the decision, builds a `DecisionEvent` and calls `KafkaTemplate.send("decisions", transactionId.toString(), event)`.
   - Any send failure, including a broker that is down and a `max.block.ms` timeout, is caught or handled in the send future and logged at WARN with the decision id. It never propagates to the caller.
   - Both ORIGINAL and REEVALUATION decisions are published.
5. **`decision.ReevaluationService.reevaluate(UUID decisionId)`**:
   - **Skips** (returns without storing anything) when the decision does not exist, is not `ORIGINAL`, is not `degraded`, or its transaction already has a `REEVALUATION`.
   - **Scores** with `ScoringClient.score(transactionId, FeatureVector.of(decision.getFeaturesJson()))`. The scoring call is made outside any open database transaction.
   - On `Unavailable` it stores nothing (logged at INFO or DEBUG) and returns, so a later delivery or the sweeper can retry.
   - On `Scored`, it evaluates `RuleEvaluator.evaluate(features, score)` against the current ACTIVE/SHADOW rules. Then, in one `@Transactional` write:
     - It takes a pessimistic write lock on the original decision row and re-checks that no REEVALUATION exists for the transaction. If one exists, it stores nothing.
     - It stores a new `Decision` with:
       - `kind = REEVALUATION`, the same transaction and a copy of the same `features_json`;
       - `score` set to the new score, and `modelVersion` resolved through `ModelVersionRepository.findFirstByVersion` (null if unknown);
       - `degraded = false`, `verdict` from the evaluation, `decidedAt = DecisionPipeline.storedInstant(Instant.now())`;
       - `latencyMs` = milliseconds from the start of `reevaluate` to the write.
     - It stores one `DecisionRuleHit` per hit, built the same way as in `DecisionWriter`. Extract or reuse that code rather than duplicating it.
     - If the verdict is REVIEW or BLOCK and no decision of the transaction has a `fraud_case`, it opens one on the new decision (OPEN, `openedAt = decidedAt`). Add a repository query for this, for example `FraudCaseRepository.existsByDecisionTransactionId(UUID)`.
     - It publishes `DecisionCommittedEvent(newDecisionId)`.
   - The original decision row, and its case, are never modified.
6. **Kafka listener.** A `@KafkaListener(topics = "decisions", groupId = "decision-service-reevaluator")` method in the `decision` package. It calls `reevaluate(event.decisionId())` only when `event.kind() == ORIGINAL && event.degraded()`, and ignores every other event.
7. **`decision.DegradedDecisionSweeper`**:
   - A `sweep()` method finds up to 200 decisions that are `kind = ORIGINAL`, `degraded = true`, `decided_at >= now − 7 days`, and whose transaction has no REEVALUATION decision. It takes the oldest first and calls `reevaluate` on each.
   - `sweep()` does nothing unless `ScoringHealth.snapshot()` has `status = "UP"` and a non-null `activeModel`.
   - Scheduling is `@Scheduled(fixedDelay = 60, timeUnit = SECONDS)`. It lives in a configuration or bean conditional on `reevaluation.sweeper.enabled`, following `ModelSyncScheduling`, and must enable scheduling itself (`@EnableScheduling`) so it does not depend on model-sync being on. `application.yml` sets it to `true`.
   - A failure on one decision is logged and does not stop the batch.
8. **Test configuration.**
   - `TestcontainersConfiguration` gets a Kafka container bean (`org.testcontainers.kafka.KafkaContainer`, image `apache/kafka:3.9.0`) with `@ServiceConnection`.
   - The `decisions` topic is created from test code only, for example a `NewTopic` bean in `TestcontainersConfiguration` or an admin call in the tests.
   - `src/test/resources/config/application.yml` sets `spring.kafka.listener.auto-startup: false` and `reevaluation.sweeper.enabled: false`, so background re-evaluation never touches other test classes. The new tests turn on what they need with properties.
9. **Tests** (JUnit, Testcontainers, scoring always a JDK `HttpServer` stub, users from `TestAuth`):
   - `decision/DecisionPublishingTests` covers Acceptance criteria 1 and 2.
   - `decision/ReevaluationTests` covers Acceptance criteria 3 to 7.
   - Await asynchronous effects with a bounded poll loop (at most about 30 s), not fixed sleeps.
10. **Docs.** In `AGENTS.md`, under "This repo", add a short **Kafka** bullet covering:
    - decisions are published by `decision.DecisionPublisher` after commit and off the request thread;
    - re-evaluation goes through `decision.ReevaluationService`, which is idempotent;
    - tests get Kafka from `TestcontainersConfiguration`, and the listener and sweeper are off in tests unless a test enables them.

    Do not edit the shared docs in `monedasegura-infra`.

## Acceptance criteria
1. **One event per decision.** After `POST /transactions` (201), a test `KafkaConsumer` on `decisions` reads exactly one record within 30 s for that transaction. Its key equals the transaction id, and its JSON value has `decisionId`, `transactionId`, `kind = ORIGINAL` and the `verdict` from the response body. Verify with `DecisionPublishingTests`.
2. **Dead broker.** In a test context whose Kafka bootstrap servers point at a closed local port, `POST /transactions` returns 201 and the wall-clock time of the request is under 500 ms, measured after one warm-up request. Verify with `DecisionPublishingTests`.
3. **Re-evaluation of a degraded APPROVE.** Decide a transaction that matches no seed rule while the scoring stub is unreachable or answers 503: it is `degraded = true`, verdict APPROVE. Then make the stub answer score 0.95 with model `v1` (an ACTIVE `model_version` row exists) and run the listener or `sweep()`. `GET /transactions/{id}` then returns two decisions:
   - first the ORIGINAL, unchanged;
   - then a `REEVALUATION` with `features` equal to the original's, `score = 0.95`, `modelVersion = v1`, `degraded = false`, verdict BLOCK and a non-null `caseId`.

   Verify with `ReevaluationTests`.
4. **Redelivery.** Calling `reevaluate` twice, or delivering the same degraded `DecisionEvent` twice to the topic, leaves exactly one `REEVALUATION` row for the transaction (`SELECT count(*) FROM decision WHERE transaction_id = ? AND kind = 'REEVALUATION'` = 1). Verify with `ReevaluationTests`.
5. **Non-degraded and scoring down.** `reevaluate` on a non-degraded ORIGINAL decision stores no REEVALUATION. `reevaluate` on a degraded decision while the stub is still unavailable stores no REEVALUATION, and the original row is unchanged. Verify with `ReevaluationTests`.
6. **No second case.** If the original degraded decision already opened a case (it matched a REVIEW or BLOCK rule without a score), the REEVALUATION with score 0.95 has no case, and the transaction still has exactly one `fraud_case` row. Verify with `ReevaluationTests`.
7. **Sweeper gate.** `DegradedDecisionSweeper.sweep()` does nothing while `ScoringHealth` is not UP with an active model. After `ScoringHealth.record("UP", "v1", now)` it re-evaluates a degraded decision whose event was never consumed. Verify with `ReevaluationTests`.
8. **No production topic creation.** `grep -rn "NewTopic\|createTopics" src/main` returns nothing.
9. **Docs.** `AGENTS.md` contains the Kafka bullet of Requirement 10.

## Out of scope
- Re-evaluating non-degraded or REEVALUATION decisions, and re-evaluating a transaction more than once.
- Changing the original decision row or its case, or closing or moving an existing case.
- Kafka topic administration in production, other topics, dead-letter topics, retry topics and Kafka transactions or exactly-once semantics.
- Recomputing features for re-evaluation: the stored `features_json` is always reused.
- New API endpoints, contract changes, Flyway migrations and changes to `GET /transactions/{id}` mapping.
- Redis, the retraining job and dashboard work.
- Edits to `monedasegura-infra`, `factory/checks.sh` or `factory/config.json`.

## Assumptions
- **Async hand-off.** The publisher sends on a separate executor, not directly in the AFTER_COMMIT listener. AFTER_COMMIT runs on the request thread, and `KafkaTemplate.send` can block up to `max.block.ms` (1 s) on metadata, which would break the 500 ms budget.
- **Row lock, no migration.** Idempotency under concurrent listener and sweeper runs uses a pessimistic lock on the original decision row. A unique index would need a `model.md` change, which is out of scope here.
- **Scoring outside the transaction.** The scoring call happens before the write transaction opens, so no DB connection is held during HTTP.
- **Unavailable is acknowledged.** When scoring is still unavailable, the Kafka record is acknowledged, not retried. The sweeper is the retry mechanism, as the issue describes.
- **`auto-offset-reset: earliest`.** A new consumer group then does not miss decisions published before its first start.
- **Off in tests.** `spring.kafka.listener.auto-startup` and `reevaluation.sweeper.enabled` are off in test config, mirroring `scoring.model-sync.enabled`. Otherwise background re-evaluation would add REEVALUATION rows to other test classes' degraded transactions.
- **Event fields.** `DecisionEvent.modelVersion` is the version string and `score` a nullable double, matching the `Decision` schema in `decision-api.yaml`.
- **Case query.** "No decision of this transaction has a case yet" is checked across all decisions of the transaction, not only the original.
