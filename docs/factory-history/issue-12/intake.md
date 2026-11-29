DECISION: ACCEPT
RISK: medium
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: a `ScoringClient` for `POST /score` with a short timeout and a circuit breaker, returning `Scored` or `Unavailable(reason)`.
- Its dependency #8 is merged: `feature.FeatureVector` exists and holds exactly the 19 catalog features.
- `scoring-api.yaml` already defines `ScoreRequest`, `ScoreResponse`, the `503` no-model case and the `X-Service-Token` header, so no contract change is needed.
- Risk is medium: it adds a new pinned dependency (Resilience4j core), has time-sensitive breaker behaviour, and sends a service secret.

## Scope
Build the `scoring` package as the issue describes:
- Configuration properties `scoring.base-url` (`${SCORING_SERVICE_URL:http://localhost:8000}`), `scoring.token` (`${SCORING_SERVICE_TOKEN:}`, empty default only), `scoring.score-timeout` 150ms, `scoring.connect-timeout` 100ms, and the breaker settings: count-based window 20, minimum 10 calls, 50 % failure rate, 120 ms slow-call threshold at 50 %, 10 s open, 3 half-open calls. All of these can be overridden, so tests can use a short open duration.
- `ScoringClient.score(UUID transactionId, FeatureVector features)` sends `{transactionId, features}` exactly as in `ScoreRequest`, with `X-Service-Token` on every call. It uses Spring `RestClient` on the JDK `HttpClient` with the connect and read timeouts, and core Resilience4j configured in code, with the version pinned in `pom.xml`.
- It returns `ScoreOutcome`, which is either `Scored{score, modelVersion, latencyMs}` or `Unavailable{reason}`, where reason is `TIMEOUT | CIRCUIT_OPEN | NO_MODEL | ERROR`. It never throws. A 503 maps to `NO_MODEL`. Any other 5xx or a connection error maps to `ERROR`. A timeout maps to `TIMEOUT`. All of these count as breaker failures. A 400, or any other 4xx such as a 401 from a wrong token, is logged as an error and returned as `ERROR`. The token value is never logged. When the breaker is open, the client returns `CIRCUIT_OPEN` without making an HTTP call.
- A `ScoringStatus` bean that exposes the breaker state and the time of its last state change.
- Tests in `ScoringClientTests` against an in-test HTTP stub (JDK `HttpServer`), with no Testcontainers needed, covering acceptance criteria 1 to 4.

Left out, as the issue says: `/retrain`, `/active-model`, `/health`, retries, and wiring the client into `POST /transactions`.

## Why
The request is a clear, self-contained slice that fits one PR. Its inputs are already in place: `src/main/java/com/monedasegura/decision/feature/FeatureVector.java` holds exactly the 19 features and serializes them flat, and `../monedasegura-infra/docs/api/scoring-api.yaml` defines every field and status the client needs. The issue doesn't say what a 401 should do. The sensible reading, which I used, is to treat it like the 400: log it and return `ERROR`.

## Questions
