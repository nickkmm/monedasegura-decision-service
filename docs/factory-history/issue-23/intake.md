DECISION: ACCEPT
RISK: medium
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: `GET /dashboard/metrics` is already in the contract, with its `DashboardMetrics` schema and the `DASHBOARD_READ` permission.
- Both dependencies are merged: #20 (Redis online store, PR #44) and #21 (retraining and the quality gate, PR #42).
- The endpoint only reads data. It builds on the decision, case and model tables and the scoring breaker state that already exist.
- Risk is medium because it pulls together several modules (decisions, cases, models, scoring, online store) and takes user-supplied time bounds into a query.

## Scope
Build `GET /api/v1/dashboard/metrics` in a new `dashboard` package, guarded by `@PreAuthorize("hasAuthority('DASHBOARD_READ')")`.

- **Window.** The optional `from` and `to` query parameters are ISO 8601 date-times. `from` defaults to now minus 24 h and `to` defaults to now. If `from` is after `to`, or either value can't be parsed, the response is 400 `application/problem+json`. The response echoes the `from` and `to` it actually used.
- **Decision stats.** One aggregate SQL query over `ORIGINAL` decisions with `decided_at` in [from, to). REEVALUATION rows are never counted. It returns:
  - `decisions`: the total count.
  - `verdicts`: counts for `APPROVE`, `REVIEW` and `BLOCK`. All three keys are always present, 0 when there are none.
  - `latencyMs`: p50, p95 and p99 from `percentile_cont` on `latency_ms`, rounded to integers, all 0 when there are no decisions.
  - `degradedRate`: degraded / decisions, 0 when there are no decisions.
  - The time bounds are bound as query parameters, never concatenated into the SQL.
- **openCases.** Cases currently `OPEN` or `IN_REVIEW`. This count ignores the time window.
- **activeModel.** The `ACTIVE` model version, mapped the same way as in `GET /models`, or `null` when there is none.
- **alerts.** An empty array when nothing is wrong. Each alert has `type`, `message` (English) and `at`:
  - `QUALITY_GATE_FAILED` when the newest model version is a `CANDIDATE` whose stored gate result failed. `at` is its `trained_at`, and the message names the failed checks.
  - `SCORING_UNAVAILABLE` when the circuit breaker is OPEN, or the last scoring health check reports no active model. `at` is when that state began.
  - `REDIS_UNAVAILABLE` when the online store status is UNAVAILABLE.
- **Tests.** Tests cover acceptance criteria 1 to 4 from the issue:
  - verdict counts, p50 at 55 ±1, `degradedRate` 0.2, and the REEVALUATION excluded;
  - the window bounds and the empty case;
  - each alert separately, plus the case with no alerts;
  - an ANALYST gets 200, a user without roles gets 403, and `from > to` gets 400.
  - The scoring-service and Redis are stubbed in these tests.

Out of scope: charts or hourly buckets, PSI drift alerts, push notifications and caching the metrics.

## Why
The contract already defines this operation and its response (`decision-api.yaml`, `/dashboard/metrics` and `DashboardMetrics`), and `MVP_PLAN.md` §3 lists it under Should, so no shared docs need to change first. The data it reads is already there: `decision.Decision`/`DecisionKind`, `cases.FraudCase`/`CaseStatus`, `model.ModelVersion`/`ModelStatus` and `scoring.ScoringStatus` (the breaker state and when it last changed). The quality gate result, the scoring health and the online store status come from #21 and #20, and the factory records both as merged. The work is a single read-only endpoint, so it fits in one PR.

## Questions
