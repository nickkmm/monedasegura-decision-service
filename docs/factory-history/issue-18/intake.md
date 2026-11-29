DECISION: ACCEPT
RISK: high
SURFACES: none
RESCOPED: no

## Summary
- Accepted as written: publish every committed decision to the `decisions` topic, and re-evaluate degraded ORIGINAL decisions through a Kafka consumer plus a periodic sweeper.
- Both dependencies are merged on `origin/develop` (#13 POST /transactions, PR #37; #15 model registry, PR #36). That gives us `DecisionCommittedEvent`, `DecisionWriter`, `DecisionPipeline` and `ScoringHealth`.
- This matches `MVP_PLAN.md` and background flow A in `architecture.md`. No contract, model or feature-catalog change is needed: the `decision.kind` enum and `features_json` already exist.
- Risk is high because of at-least-once delivery, idempotency under redelivery, case creation and the 500 ms critical path.

## Scope
Build what issue #18 describes:
- **Dependencies:** the Spring Kafka starter, configured from `SPRING_KAFKA_BOOTSTRAP_SERVERS`. Production code never creates the `decisions` topic; tests create it.
- **Producer:** key = transaction id, JSON value, `acks=all`, `max.block.ms` = 1 s.
- **Consumer:** group `decision-service-reevaluator`, at-least-once, acknowledged only after processing.
- **Testcontainer:** Kafka (`apache/kafka:3.9.0`) added to the shared `TestcontainersConfiguration` with `@ServiceConnection`.
- **Publishing:** `DecisionPublisher` listens to `DecisionCommittedEvent` after commit and sends `DecisionEvent {decisionId, transactionId, kind, verdict, score, degraded, modelVersion, decidedAt}` asynchronously.
  - A send failure or a dead broker is only logged. It never fails or slows `POST /transactions`.
  - REEVALUATION decisions are published too.
- **`ReevaluationService.reevaluate(decisionId)`:**
  - Does nothing unless the decision is ORIGINAL and degraded, and its transaction has no REEVALUATION yet.
  - Re-scores the stored `features_json` through `ScoringClient`. If scoring is still unavailable, it stores nothing.
  - Otherwise it evaluates the current ACTIVE/SHADOW rules with the new score. In one transaction it stores a REEVALUATION decision: same features, new score, model version, `degraded = false`, its own latency and `decidedAt`, plus its rule hits.
  - It opens a case only if the verdict is REVIEW/BLOCK and no decision of that transaction already has a case.
  - It then publishes the new decision's `DecisionCommittedEvent`.
  - It never changes the original decision row.
- **Triggers:**
  - A `@KafkaListener` on `decisions` calls the service for degraded ORIGINAL events.
  - `DegradedDecisionSweeper` runs every 60 s. When `ScoringHealth` reports UP with an active model, it re-evaluates degraded ORIGINAL decisions from the last 7 days that have no REEVALUATION, in batches of 200.
- **Tests:** acceptance criteria 1 to 4 of the issue (`DecisionPublishingTests`, `ReevaluationTests`, redelivery and idempotency, scoring still down, no duplicate case). The scoring-service is always a stub in tests.

Left out, as the issue says: re-evaluating non-degraded decisions, Kafka topic administration in production, and any other topic.

## Why
The issue is detailed and fits the MVP. It is backed by `architecture.md` flow A (reuse `features_json`, skip decisions that already have a REEVALUATION) and `MVP_PLAN.md` ("a Spring consumer re-evaluates degraded decisions"). The merged code has the hooks it needs: `DecisionWriter` publishes `DecisionCommittedEvent` inside the write transaction for AFTER_COMMIT listeners, `scoring.ScoringHealth` holds the `/health` snapshot, and `DecisionKind.REEVALUATION` and the `kind` check are already in `V1__schema.sql`. It is large, but it is one coherent change: the acceptance criteria tie the publisher, consumer and sweeper together, so it stays one PR.

## Questions
