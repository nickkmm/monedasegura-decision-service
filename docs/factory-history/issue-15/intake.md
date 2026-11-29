DECISION: ACCEPT
RISK: medium
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: model registry read, manual activation of a CANDIDATE, and a sync loop that keeps the scoring-service serving the ACTIVE version.
- The contracts it needs already exist in `monedasegura-infra` (`/models`, `/models/{modelId}/activate`, `ModelVersion` in decision-api; `/active-model`, `/health`, `RetrainRequest` in scoring-api), so no doc change comes first.
- The `model_version` entity and repository are already in this repo; this task adds the client, the service, the endpoints and the scheduled sync.
- Risk is medium: activation must change two rows atomically and only after the scoring-service confirms, and the endpoints are permission-gated.

## Scope
Build:
- **Scoring model client** (`scoring` package, same base URL and service token as `ScoringClient`):
  - `health()` returns `{status, activeModel}`, where `activeModel` may be null.
  - `setActiveModel(version, artifactUri, sha256)` with a 30 s timeout. It returns a typed success or failure that carries the scoring error detail (404 missing file, 422 SHA mismatch, 5xx, timeout).
  - `retrain(RetrainRequest)` with a 120 s timeout, mapping 201, 409, 422 and 5xx/timeout to typed results. Only the client method and a test of that mapping are built here; nothing calls it yet.
- **`GET /models`** (`MODEL_READ`): returns every version, newest `trainedAt` first, as `ModelVersion`. `metrics` comes from `metrics_json` (prAuc, precision, recall, featureImportance, plus rocAuc/rows/positives when present). `qualityGate` `{passed, checks:[{name, passed, detail}]}` is included only when it is stored. `trainedBy` is a `UserRef`, or null.
- **Activation service plus `POST /models/{modelId}/activate`** (`MODEL_TRAIN`):
  - An unknown id returns 404. A version that is not `CANDIDATE` returns 409.
  - It calls `setActiveModel` with the row's version, artifact URI and SHA-256 before touching the database. If the scoring-service fails, nothing changes and the API returns 409 with the scoring error as the detail.
  - On success, one transaction sets the candidate to ACTIVE and the previous ACTIVE to RETIRED, so exactly one ACTIVE remains. The response is the activated `ModelVersion`.
- **Model sync** (`scoring.model-sync.enabled`, off in tests unless a test turns it on):
  - Runs once at startup and then every 30 s (fixed delay) and reads `health()`.
  - If an ACTIVE row exists and `activeModel` differs from it, it calls `setActiveModel` with that row.
  - It stores the last health result (status, activeModel, checkedAt) in a `ScoringHealth` bean that other modules can read.
  - Failures are logged and never thrown.
- Tests for acceptance criteria 1 to 4 in the issue, using the JDK `HttpServer` stub and `TestAuth`. They include a 403 for a user without `MODEL_READ` on the list and one without `MODEL_TRAIN` on activate.

Left out, as the issue says: training and the quality gate, `POST /models/retrain`, reading or uploading model files, drift detection, and any consumer of `ScoringHealth` (re-evaluator, dashboard).

## Why
The decision-api and scoring-api contracts in `../monedasegura-infra/docs/api/` already define every operation and schema this needs. `model/ModelVersion.java` and `ModelVersionRepository` already map `model_version`, so no migration should be needed. The work fits in one PR. It sits next to the existing `ScoringClient` and reuses the `web` exceptions and RBAC helpers, and the issue's acceptance criteria are specific and testable.
