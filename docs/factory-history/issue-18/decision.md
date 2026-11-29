ESCALATE

## Summary
- Round 3 only did what feedback 1 asked: it merged `origin/develop` (PR #39, the cases API) and resolved the conflicts by keeping both sides. Against develop, `AGENTS.md` gains just the Kafka bullet and `FraudCaseRepository` gains just `existsByDecisionTransactionId`.
- The feature is unchanged since round 2. Every committed decision is published to `decisions` by an `@Async` AFTER_COMMIT listener. `ReevaluationService` stores at most one REEVALUATION per degraded ORIGINAL, using a row lock plus a re-check. The Kafka listener and a 60 s sweeper both call it.
- Round 3 gate: `GATE: PASS`, 206 tests, 0 failures. The code review is `VERDICT: PASS` with no findings.
- This is escalated because the PR adds two dependencies (`spring-boot-starter-kafka`, and `testcontainers-kafka` in test scope). Both are Boot-managed with no explicit versions. Everything else checks out.

## Why
All spec acceptance criteria are met and backed by named tests that pass in the round-3 gate. The final review has no findings, and its one Note is harmless. The change stays inside intake's Scope: no migration, no contract or model change, no new environment variable (`SPRING_KAFKA_BOOTSTRAP_SERVERS` is already in compose), and no changes to compose, CI, JWT handling or permissions. It is escalated only because adding a dependency needs a person's OK.

## Acceptance criteria
1. One event per decision: met. `DecisionPublishingTests.aDecisionIsPublishedOnceKeyedByItsTransaction` reads exactly one record keyed by the transaction id, with `decisionId`, `transactionId`, `kind=ORIGINAL` and the response's verdict.
2. Dead broker: met. `DecisionPublishingTests.WithADeadBroker` gets a 201 in under 500 ms after a warm-up request. I checked that `DecisionPublisher.publish` is `@Async` on an AFTER_COMMIT listener and catches every failure, both thrown and in the send future.
3. Re-evaluation of a degraded APPROVE: met. `ReevaluationTests.theListenerReevaluatesADegradedApproveAsABlock` checks the unchanged ORIGINAL, then a REEVALUATION with the same features, score 0.95, model v1, `degraded=false`, verdict BLOCK and a `caseId`.
4. Redelivery: met. Sequential, concurrent and redelivered-event tests each leave a REEVALUATION count of 1. The cause is in `DecisionWriter.writeReevaluation`: `lockById` (PESSIMISTIC_WRITE), then `existsByTransactionIdAndKind`.
5. Non-degraded and scoring down: met. Both tests store nothing, and the original row is the same before and after.
6. No second case: met (spot-checked). `writeReevaluation` passes `!cases.existsByDecisionTransactionId(txId)` as `mayOpenCase`. `ReevaluationTests` counts `fraud_case` rows joined through `decision` for the transaction and expects 1.
7. Sweeper gate: met. `sweep()` returns early unless the status is `"UP"` and `activeModel` is non-null. The test covers null, DEGRADED, UP/null and UNREACHABLE, then UP/v1.
8. No production topic creation: met. I ran `grep -rn "NewTopic\|createTopics" src/main` and it printed nothing (exit 1). The only `NewTopic` is in the test `TestcontainersConfiguration`.
9. Docs: met. `AGENTS.md` has the Kafka bullet after develop's Cases bullet.

## For the human
Recommendation: merge

Every gate check passes. The one decision you need to make:
- **Accept the new dependencies** in `pom.xml`: `spring-boot-starter-kafka`, plus `testcontainers-kafka` in test scope. Both are Boot-managed with no explicit versions. Kafka is part of the planned stack (`MVP_PLAN.md`, architecture flow A), but a new dependency always needs a person's OK.

Worth knowing before you merge, though none of these blocks it:
- **The test broker is not a container bean.** The issue asked for a `@ServiceConnection` container bean. Instead, one static `KafkaContainer` is exposed through a `KafkaConnectionDetails` bean and shared by the whole test JVM. That is what fixed the round-1 gate failure, where Docker ran out of memory. It is test-only and explained in a comment.
- **Sends can queue while the broker is down.** `@Async` uses Boot's default task executor, and each failing send holds a thread for up to `max.block.ms` (1 s). The request path is unaffected. Consider a bounded executor later if that matters.
- **The listener uses Spring Kafka's default error handler.** A record that keeps failing is retried and then skipped. The sweeper picks the decision up later, so nothing is lost.
- **The merge in round 3 was minimal.** It added no code beyond keeping both sides of `AGENTS.md` and `FraudCaseRepository.java`.

Files to look at:
- `pom.xml`
- `src/main/java/com/monedasegura/decision/decision/DecisionWriter.java` (`writeReevaluation`, `store`)
- `src/main/java/com/monedasegura/decision/decision/ReevaluationService.java`
- `src/main/java/com/monedasegura/decision/decision/DecisionPublisher.java`
- `src/main/resources/application.yml` (the `spring.kafka` block, `reevaluation.sweeper.enabled`)
- `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java`
- `src/main/java/com/monedasegura/decision/cases/FraudCaseRepository.java` (merge result)
