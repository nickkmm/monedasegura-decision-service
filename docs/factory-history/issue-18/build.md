STATUS: READY

# Build: Publish decisions to Kafka and re-evaluate degraded decisions

## Summary
- Every committed decision (ORIGINAL and REEVALUATION) is published to `decisions`, keyed by transaction id, by an `@Async` AFTER_COMMIT listener. A dead broker only logs a WARN and never slows `POST /transactions`.
- `ReevaluationService.reevaluate` re-scores a degraded ORIGINAL from its stored `features_json` and stores one REEVALUATION (hits, plus a case only if the transaction has none). A row lock and an existence check make it idempotent.
- The Kafka listener and the 60 s `DegradedDecisionSweeper` (gated on scoring UP with an active model) both call it. Both are off in tests.
- Tests share one Kafka broker (`apache/kafka:3.9.0`) per test JVM; round 2 made that change because one broker per test context starved Docker. New `DecisionPublishingTests` (2 tests) and `ReevaluationTests` (7 tests).
- Round 3 merged `origin/develop` (PR #39, the cases API) into the branch. The conflicts in `AGENTS.md` and `FraudCaseRepository` were resolved by keeping both sides. The gate passes with 206 tests. Draft PR #40.

## Changes
- `pom.xml`: `spring-boot-starter-kafka`, plus `testcontainers-kafka` (test). No versions. The Boot Kafka test starter wasn't needed (the Kafka `@ServiceConnection` factory ships in `spring-boot-kafka`).
- `src/main/resources/application.yml`: `spring.kafka` settings:
  - producer: String key, `JacksonJsonSerializer` value, `acks: all`, `max.block.ms: 1000`;
  - consumer: group `decision-service-reevaluator`, `earliest`, auto-commit off, JSON value deserializer mapped to `DecisionEvent`;
  - listener: `ack-mode: record`;
  - plus `reevaluation.sweeper.enabled: true`.
  - Bootstrap servers come from `SPRING_KAFKA_BOOTSTRAP_SERVERS` (relaxed binding). The deserializer is `JacksonJsonDeserializer` wrapped in `ErrorHandlingDeserializer`, so one bad record is logged and skipped instead of failing every poll.
- `DecisionServiceApplication`: `@EnableAsync`.
- `decision/DecisionEvent` (new): the record from Requirement 3.
- `decision/DecisionPublisher` (new): `@Async @TransactionalEventListener(AFTER_COMMIT)` on `DecisionCommittedEvent`. It loads the decision with its transaction and model, then calls `KafkaTemplate.send("decisions", txId, event)`. Failures (thrown or in the future) are logged at WARN with the decision id.
- `decision/DecisionWriter`: the hit and case code moved into a private `store(...)` that `write` and the new `writeReevaluation` share. `writeReevaluation` (`@Transactional`):
  - takes the `PESSIMISTIC_WRITE` lock on the original row and re-checks for a REEVALUATION;
  - copies `features_json`;
  - opens a case only if `!FraudCaseRepository.existsByDecisionTransactionId(txId)`;
  - publishes `DecisionCommittedEvent`.
- `decision/DecisionRepository`: adds `existsByTransactionIdAndKind`, `findWithTransactionAndModelById` (fetch join), `lockById` (`@Lock(PESSIMISTIC_WRITE)`) and `findDegradedWithoutReevaluation(since, Limit)` (oldest first).
- `cases/FraudCaseRepository`: `existsByDecisionTransactionId`, kept next to develop's case-queue, take and resolve queries after the round-3 merge.
- `decision/ReevaluationService` (new):
  - skips a decision that is missing, not ORIGINAL, not degraded or already re-evaluated;
  - scores outside any transaction and returns on `Unavailable` (INFO log);
  - on a score, evaluates the rules and builds the REEVALUATION (score, model resolved with `findFirstByVersion`, `degraded=false`, `storedInstant` time, latency from the start of the call), then calls `writeReevaluation`.
- `decision/ReevaluationListener` (new): `@KafkaListener(id="reevaluation", topics="decisions", groupId="decision-service-reevaluator")`. It re-evaluates only ORIGINAL events with `degraded` set.
- `decision/DegradedDecisionSweeper` (new): `sweep()` is gated on `"UP"` plus a non-null `activeModel`. It takes up to 200 decisions from the last 7 days, and a failure on one decision is logged without stopping the batch. `DegradedDecisionSweeperScheduling` (new) has `@EnableScheduling`, `@ConditionalOnBooleanProperty("reevaluation.sweeper.enabled")` and `@Scheduled(fixedDelay = 60, timeUnit = SECONDS)`.
- `src/test/.../TestcontainersConfiguration`:
  - one static `KafkaContainer` (`apache/kafka:3.9.0`, auto-create off as in docker-compose), started on first use and shared by every test context in the JVM;
  - a `KafkaConnectionDetails` bean that points at it, plus a static `kafkaBootstrapServers()` for the tests;
  - a test-only `NewTopic("decisions", 3, 1)`;
  - `KAFKA_LISTENERS` overridden to `PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094`, because Kafka 3.9.0 refuses to start with the Testcontainers default `0.0.0.0` listeners ("advertised.listeners cannot use the nonroutable meta-address 0.0.0.0").
  - The broker is deliberately not a `@ServiceConnection` container bean, as the spec suggested. Boot's `TestcontainersLifecycleBeanPostProcessor` closes a container bean when its context closes, which would stop a shared broker. A broker per context, as in round 1, started 11+ Kafka JVMs and exhausted Docker's memory.
- `src/test/resources/config/application.yml`: `spring.kafka.listener.auto-startup: false` and `reevaluation.sweeper.enabled: false`.
- `src/test/.../decision/DecisionTopic` (new helper): reads the topic from the beginning, checks the consumer group has caught up, and runs a bounded 30 s poll.
- `src/test/.../decision/DecisionPublishingTests` and `ReevaluationTests` (new).
- `AGENTS.md`: a **Kafka** bullet under "This repo", after develop's **Cases** bullet.

## Acceptance criteria
1. [x] **One event per decision.** `DecisionPublishingTests.aDecisionIsPublishedOnceKeyedByItsTransaction`: after a 201, a test consumer reads the topic from the beginning to the end offsets. It finds exactly 1 record with key = transaction id, and its JSON has `decisionId`, `transactionId`, `kind=ORIGINAL` and the response's `verdict`. Passed.
2. [x] **Dead broker.** `DecisionPublishingTests.WithADeadBroker.aTransactionIsStillDecidedWithinTheBudget` runs in its own context, where a `@Primary KafkaConnectionDetails` points at a closed loopback port. After one warm-up request, the timed `POST /transactions` returns 201 in under 500 ms. The log shows `Publishing decision ... failed: KafkaException: Send failed` on `task-1`/`task-2` threads (not the request thread). Passed.
3. [x] **Re-evaluation of a degraded APPROVE.** `ReevaluationTests.theListenerReevaluatesADegradedApproveAsABlock`: the stub answers 503, so the decision is degraded APPROVE with a null score. The stub then answers 0.95/v1 (an ACTIVE v1 row exists) and the Kafka listener is started. `GET /transactions/{id}` then returns 2 decisions:
   - decisions[0] is identical to the ORIGINAL as read before;
   - decisions[1] is a REEVALUATION with the same `features`, score 0.95, `modelVersion` v1, `degraded=false`, verdict BLOCK and a non-null `caseId`.

   The topic also holds ORIGINAL then REEVALUATION for the key. Passed.
4. [x] **Redelivery.**
   - `callingReevaluateTwiceOrConcurrentlyStoresOneReevaluation`: two sequential calls, then three concurrent calls on another decision. Each transaction ends with REEVALUATION count = 1.
   - `aRedeliveredEventStoresOneReevaluation`: the same degraded `DecisionEvent` is sent twice more on top of the published one, and the listener is started. It waits until the group has committed up to the end offsets, and the count is 1.

   Both passed.
5. [x] **Non-degraded and scoring down.**
   - `aDecisionThatIsNotDegradedIsNotReevaluated`: count 0, and no score call is made.
   - `whileScoringIsDownNothingIsStoredAndTheOriginalIsUnchanged`: one score call is made and the count is 0. The original row (kind, verdict, score, degraded, features, latency, decided_at, model) is the same before and after.

   Both passed.
6. [x] **No second case.** `aTransactionWithACaseDoesNotGetASecondOne`: an amount of 3,000,000 from a new device gives a degraded REVIEW with a case, through HIGH_AMOUNT_NEW_DEVICE. The REEVALUATION is BLOCK with `caseId` null, decisions[0] keeps its case, and the `fraud_case` count for the transaction is 1. Passed.
7. [x] **Sweeper gate.** `theSweeperWaitsForAHealthyScoringServiceWithAModel`, with the listener stopped so the event is never consumed. `sweep()` makes no score calls and stores nothing while the health snapshot is null, `DEGRADED`/v1, `UP`/null or `UNREACHABLE`. After `record("UP","v1",now)` it stores 1 REEVALUATION (BLOCK). Passed.
8. [x] **No production topic creation.** `grep -rn "NewTopic\|createTopics" src/main` prints nothing (exit 1).
9. [x] **Docs.** `AGENTS.md` has the Kafka bullet: publisher after commit and off the request thread, idempotent `ReevaluationService`, Kafka from `TestcontainersConfiguration`, and listener and sweeper off in tests.

## Validation
- `./mvnw -B test -Dtest='DecisionPublishingTests,ReevaluationTests'`: 9 tests, 0 failures.
- Round 2: `./mvnw -B test -Dtest='DecisionPublishingTests,ReevaluationTests,TransactionIngestionTests'`: 22 tests, 0 failures.
- Round 2: `bash <main checkout>/factory/checks.sh` (`./mvnw -B verify`): exit 0, BUILD SUCCESS, 181 tests, 0 failures, 0 errors, total time 02:01 min. One Kafka container was created (11 Postgres).
- Round 3, after the merge: `bash <main checkout>/factory/checks.sh` exited 0 with BUILD SUCCESS, 206 tests, 0 failures, 0 errors, total time 02:08 min.
- `grep -rn "NewTopic\|createTopics" src/main`: no output (checked again in round 3).
- `git status --porcelain`: clean after the commits.

## Log
### Round 1
- Implemented the spec: dependencies, Kafka config, `DecisionEvent`, `DecisionPublisher`, `ReevaluationService` with the shared `DecisionWriter.store`, listener, sweeper and scheduling, test containers and config, two test classes, and the AGENTS.md bullet.
- Problems found and fixed while testing:
  - `apache/kafka:3.9.0` would not start with the Testcontainers default listeners (`0.0.0.0`). Fixed by overriding `KAFKA_LISTENERS` with empty hosts, as docker-compose does.
  - The `DeadBroker` `@TestConfiguration` was first a static nested class of `DecisionPublishingTests`, so Boot picked it up for the outer context too. Moved it into the `@Nested` class.
  - The topic metadata can be empty right after creation, so the test consumer now polls `partitionsFor` until the deadline.
- Decisions I made inside the spec:
  - The topic is created by a test-only `NewTopic` bean. The dead-broker context sets `spring.kafka.admin.auto-create=false` so `KafkaAdmin` does not wait on a dead broker at startup.
  - Tests start and stop the listener container through `KafkaListenerEndpointRegistry` rather than by flipping the property per class. That keeps the "event never consumed" sweeper test deterministic within one context.
- Pushed `factory/013-publish-decisions-to-kafka` and opened draft PR #40.

### Round 2
- Gate failure (round-1/checks.md, commit 942caea): `checks.sh` exited 1 after 955 s.
  - The errors were in `ModelRegistryTests` (7), `RuleActivationEndToEndTests` (1) and `TransactionIngestionTests` (13). Each failed with `Container startup failed`, `Timed out waiting for log output matching '.*database system is ready to accept connections.*'`.
  - Cause: round 1 made `KafkaContainer` a bean of `TestcontainersConfiguration`, so every cached test context started its own broker. A dozen Kafka JVMs, on top of the Postgres containers, exhausted the 5.8 GB Docker VM.
  - Fix: one static broker for the whole test JVM, exposed through a `KafkaConnectionDetails` bean (a container bean would be closed by Boot when its context closes). The tests read the bootstrap servers from `TestcontainersConfiguration.kafkaBootstrapServers()`. The full gate now runs in about 2 minutes with a single Kafka container.
- Environment cleanup: the round-1 gate's test JVMs had exited but left 36 containers running from their sessions (17 Kafka and 19 Postgres, all from this branch's round-1 code). No live process owned them, so I removed them with `docker rm -f` by testcontainers session id. No other containers were touched.
- Commit `47a0c98` "Share one Kafka test broker across test contexts", pushed to the PR branch.

### Round 3
- Feedback 1 (@nickkmm): PR #39 (issue #17) is in develop. Bring the branch up to date and resolve the conflicts by keeping both sides, with no other changes.
  - `git merge origin/develop` conflicted in two files, as expected:
    - `AGENTS.md`: kept the **Cases** bullet from develop, followed by the **Kafka** bullet from this branch.
    - `src/main/java/com/monedasegura/decision/cases/FraudCaseRepository.java`: kept `existsByDecisionTransactionId` from this branch plus `findQueue`, `findWithDetailsById`, `take` and `resolve` from develop.
  - No other edits.
- `factory/checks.sh` passed: 206 tests (181 before, plus develop's case tests).
- Merge commit `0f9babe`, pushed to the PR branch.
