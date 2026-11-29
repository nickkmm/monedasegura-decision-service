DECISION: ACCEPT
RISK: high
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: `POST /transactions` runs the whole decision path, and `GET /transactions/{transactionId}` returns a transaction with all its decisions.
- Everything it needs is already in `develop`: the feature service, rule evaluator, scoring client, schema (V1) and the `web` exceptions.
- It matches `decision-api.yaml` (`/transactions`, `IdempotencyKey` 8 to 64 chars, `TransactionResult`, `TransactionDetail`, the `scenario` visibility rule), so no contract change is needed first.
- Risk is high. The task writes money-related rows in one transaction, handles idempotency races, depends on permissions and masks personal data.

## Scope
Build exactly what issue #13 specifies:
- **`DecisionPipeline.submit(command, idempotencyKey)`** in the `decision` package returns `(TransactionResult, replay)`. The steps:
  - Idempotency check. A matching body is a replay: it returns 200 and nothing is evaluated, stored or published. A different body returns 422 problem+json and nothing is stored. A unique-constraint race reloads the stored row and returns it as a replay.
  - Customer lookup: 404 if the customer doesn't exist.
  - Device lookup by fingerprint. An unknown fingerprint creates a new device with `os = deviceOs` and `first_seen_at = occurredAt`. `occurredAt` defaults to server time.
  - Compute features before any write.
  - `BALANCE_QUERY` is stored only, with `decision: null` and no scoring.
  - Otherwise call `ScoringClient.score`. `Unavailable` means degraded: score and model are null. The model version id is looked up from `model_version.version`.
  - Call `RuleEvaluator` with the score.
  - One `@Transactional` write: the transaction, the decision (ORIGINAL, `features_json` with the exact 19 features, `latency_ms` from a monotonic clock, measured up to just before commit), one rule hit per evaluated version, and an OPEN, unassigned `fraud_case` for REVIEW and BLOCK.
  - After commit, publish `TransactionCommittedEvent` (for every stored transaction, including `BALANCE_QUERY`) and `DecisionCommittedEvent` (when a decision was stored). Nothing slow runs before the response.
- **`POST /transactions`** needs `SIMULATOR_RUN`. `Idempotency-Key` is required (400 if missing or outside 8 to 64 chars). It returns 201 on the first submit and 200 on a replay, and always stores `source = SIMULATOR`, `scenario = NORMAL`.
- **`GET /transactions/{transactionId}`** needs `CASE_READ`. It returns `TransactionDetail` with the masked customer, and decisions listed ORIGINAL first, then re-evaluations by `decided_at`. Unknown ids return 404.
- **Response rules.** `scenario` is included only for callers with `DASHBOARD_READ`. `modelVersion` is the version string. Each rule hit carries the rule code, version and action. `caseId` is set when a case was opened.
- **`CustomerMasker`** in the `customer` package:
  - `maskedName` keeps the first word as is; every other word becomes its first letter plus `***` ("María F*** G***").
  - `maskedDocument` is `****` plus the last 4 characters.
  - The full name and document are never serialized. Per the follow-up comment, they are never logged raw on the decision path either.
- **Tests** cover acceptance criteria 1 to 7 of the issue, with Testcontainers Postgres and a JDK `HttpServer` scoring stub, plus a 403 test for each permission.

Left out, as the issue says: `/session-events`, the Redis and Kafka listeners, the simulator, the case queue endpoints, re-evaluation, and any feature not in `features.md`.

## Why
The request is precise, part of the MVP's critical path, and consistent with `decision-api.yaml` lines 97 to 151 and 915 to 994. Its dependencies are already in the code: `feature.FeatureService.compute`, `rule.RuleEvaluator.evaluate(features, score)`, the `scoring.ScoringClient`/`ScoreOutcome` pair, and the V1 tables with the unique `idempotency_key`, `features_json` and `latency_ms`. It is large but forms one piece of behaviour that can't be split usefully: the pipeline, its endpoint and its read-back. So it stays one PR.

## Questions
