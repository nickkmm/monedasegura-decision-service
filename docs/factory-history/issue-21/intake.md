DECISION: ACCEPT
RISK: high
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: one retraining flow (training set, `/retrain` call, CANDIDATE registration, quality gate, auto-activation) with three triggers: the daily cron, `POST /models/retrain` and the startup bootstrap.
- Both dependencies are merged: #15 (PR #36, `ScoringModelClient.retrain`, `ModelActivationService`) and #17 (PR #39, case resolution and labels).
- The contract (`decision-api.yaml` `/models/retrain`, `ModelVersion.qualityGate`; `scoring-api.yaml` `/retrain`) and `model.md` §8 already describe everything needed, so no doc change comes first.
- Risk is high because a passing run switches the model that scores live traffic, and the run needs a lock and background scheduling.

## Scope
Build what the issue specifies, in one PR:
- **Training set.** One row per RESOLVED `fraud_case`, built from the case's ORIGINAL decision `features_json`, with label 1 for CONFIRMED_FRAUD and 0 for DISMISSED. OPEN and IN_REVIEW cases are left out. Then one row per `SEED_DATASET` transaction that is not BALANCE_QUERY. Its 19 features are computed on the Postgres path as of its `occurred_at`, with the transaction itself excluded, and its label is 1 when `scenario = DATASET_FRAUD`, else 0. Seed rows are computed in batches and cached in memory after the first build. `retraining.seed-limit` (unlimited by default) caps them. A row's `features` holds only the 19 catalog names, never `scenario` or `source`.
- **Run.** Only one run at a time; a second concurrent run gets a 409. The next version is `v{n+1}` over every `model_version` row (v1 when there are none). The service calls the scoring-service `/retrain` with `randomSeed: 42` and registers the result as a CANDIDATE with its algorithm, metrics, artifact URI, SHA-256, trigger, trainer (null for SCHEDULED) and `trained_at`.
- **Quality gate.** It checks `MIN_NEW_LABELS` (at least `retraining.min-new-labels`, default 50, cases resolved since the ACTIVE model's `trained_at`), `PR_AUC_NOT_WORSE` (candidate ≥ active) and `RECALL_NOT_WORSE` (candidate ≥ active − 0.02). Every check passes when there is no ACTIVE model. Each check stores a `detail` with the compared numbers, and the result goes in `metrics_json.qualityGate`. If the gate passes, the model is activated through `ModelActivationService.activate`. If it fails, the model stays CANDIDATE.
- **Errors on the manual endpoint.** Scoring unreachable or timing out: 503 problem+json. Scoring 409 or 422: 409 carrying the scoring detail.
- **Triggers.**
  - A `@Scheduled(cron = "0 0 2 * * *", zone = "America/Bogota")` job runs with SCHEDULED, gated by `retraining.schedule-enabled`.
  - `POST /models/retrain` (`MODEL_TRAIN`) runs with MANUAL and the caller as trainer, and returns 201 `ModelVersion` including `qualityGate`.
  - A one-shot async bootstrap at startup runs when there is no `model_version` row and seed transactions exist, gated by `retraining.bootstrap-enabled`.
  - The schedule and the bootstrap are on by default and off in tests.
- Tests cover acceptance criteria 1 to 5, with the scoring-service stubbed.

Left out, as the issue says: training in Java, file uploads, drift/PSI, hyperparameter choice, and any change to the gate thresholds in the docs. The dashboard alert for a failed gate is later work.

## Why
The flow follows `docs/model.md` §8 and the `/models/retrain` contract exactly, and the pieces it builds on are merged. Job 009 (#15) added `ScoringModelClient.retrain` with typed `RetrainOutcome`s and `ModelActivationService.activate`, and job 012 (#17) added case resolution. `feature.FeatureInput` already takes an `occurredAt` and an `excludeTransactionId`, so point-in-time seed features need no new feature code. It is a large task, but it is one coherent flow with clear acceptance criteria. Splitting off the triggers would leave a service that nothing calls.

## Questions
