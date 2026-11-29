ESCALATE

## Summary
- Every committed decision (ORIGINAL and REEVALUATION) is now published to the `decisions` topic by an `@Async` AFTER_COMMIT listener, keyed by transaction id. A dead broker only logs a WARN.
- `ReevaluationService` re-scores a degraded ORIGINAL from its stored `features_json` and stores at most one REEVALUATION per transaction. It takes a row lock and re-checks under it, and opens a case only if the transaction has none. The Kafka listener and a 60 s sweeper (only when scoring is UP with a model) both call it.
- Round 1 failed the gate because each cached test context started its own Kafka broker and Docker ran out of memory. Round 2 shares one broker per test JVM. The gate passes (181 tests) and the code review passed with no findings.
- This is escalated because it adds two dependencies: `spring-boot-starter-kafka`, plus `testcontainers-kafka` in test scope. Both are Boot-managed with no explicit versions. Everything else checks out.

## Why
All spec criteria are met and backed by named tests. The final round says `GATE: PASS` and the only review says `VERDICT: PASS`, and its one Note is harmless (a cheap pre-check before the locked re-check). The change stays inside intake's Scope and matches `architecture.md` flow A and `model.md` §2 and §9: no migration, no contract change, no new environment variable (`SPRING_KAFKA_BOOTSTRAP_SERVERS` is already in `docker-compose.yml`), and no compose or CI edits. It is escalated only because it adds new dependencies, which a person must accept.

## Acceptance criteria
1. One event per decision: met. `DecisionPublishingTests.aDecisionIsPublishedOnceKeyedByItsTransaction` reads exactly one record, keyed by the transaction id, with `decisionId`, `transactionId`, `kind=ORIGINAL` and the response's verdict. It passed in the round-2 gate.
2. Dead broker: met. `DecisionPublishingTests.WithADeadBroker` points `KafkaConnectionDetails` at a closed port and gets a 201 in under 500 ms after a warm-up request. The send runs on `task-*` threads, as the `@Async` on `DecisionPublisher.publish` shows.
3. Re-evaluation of a degraded APPROVE: met. `ReevaluationTests.theListenerReevaluatesADegradedApproveAsABlock` asserts that the original is unchanged, followed by a REEVALUATION with the same features, score 0.95, model v1, `degraded=false`, verdict BLOCK and a non-null `caseId`.
4. Redelivery: met. `callingReevaluateTwiceOrConcurrentlyStoresOneReevaluation` and `aRedeliveredEventStoresOneReevaluation` each end with a REEVALUATION count of 1. I spot-checked the code: `DecisionWriter.writeReevaluation` takes the `PESSIMISTIC_WRITE` lock through `lockById`, then re-checks `existsByTransactionIdAndKind`, so the guard is real.
5. Non-degraded and scoring down: met. `aDecisionThatIsNotDegradedIsNotReevaluated` stores nothing and makes no score call. `whileScoringIsDownNothingIsStoredAndTheOriginalIsUnchanged` compares the full original row before and after.
6. No second case: met. In `aTransactionWithACaseDoesNotGetASecondOne`, the REEVALUATION is BLOCK with a null `caseId` and the `fraud_case` count is 1. In the code, `store(..., !cases.existsByDecisionTransactionId(txId))` checks across all of the transaction's decisions.
7. Sweeper gate: met. `theSweeperWaitsForAHealthyScoringServiceWithAModel` makes no score calls while health is null, DEGRADED, UP with no model or UNREACHABLE, and re-evaluates once health is `UP`/v1.
8. No production topic creation: met. I ran `grep -rn "NewTopic\|createTopics" src/main` and it printed nothing (exit 1). The only `NewTopic` is in the test `TestcontainersConfiguration`.
9. Docs: met. The diff adds the Kafka bullet to `AGENTS.md` under "This repo".

## For the human
Recommendation: merge

Every gate check passes. The decision you need to make:
- **Accept the new dependencies** in `pom.xml`: `spring-boot-starter-kafka`, plus `testcontainers-kafka` in test scope. Both are Boot-managed with no explicit versions. Kafka was always part of the planned stack (`MVP_PLAN.md`), but adding a dependency always needs a person's OK.

Worth knowing before you merge, though none of these blocks it:
- **The test broker is not a container bean.** The issue asked for Kafka as an `@ServiceConnection` container bean in `TestcontainersConfiguration`. Instead there is one static `KafkaContainer`, exposed through a `KafkaConnectionDetails` bean and shared by the whole test JVM. That is what fixed the round-1 gate failure (one broker per cached context starved Docker). It is test-only and is explained in a comment.
- **Sends queue up while the broker is down.** `@Async` uses Boot's default task executor. When the broker is down, each send holds an executor thread for up to `max.block.ms` (1 s), so under sustained load with Kafka down, publish tasks queue in memory. The request path is unaffected. Consider a bounded executor later if this matters for the demo.
- **The listener has no explicit error handler.** If the DB fails during a listener re-evaluation, Spring Kafka's default error handler retries the record and then skips it. The sweeper re-evaluates it later, so nothing is lost.

Files to look at:
- `src/main/java/com/monedasegura/decision/decision/DecisionWriter.java`: `writeReevaluation` and `store`
- `src/main/java/com/monedasegura/decision/decision/ReevaluationService.java`
- `src/main/java/com/monedasegura/decision/decision/DecisionPublisher.java`
- `src/main/resources/application.yml`: the `spring.kafka` block and `reevaluation.sweeper.enabled`
- `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java`
- `pom.xml`
