# Add the dashboard metrics endpoint

> Issue #23: Add the dashboard metrics endpoint (Should)

## Summary
- Build the read-only `GET /api/v1/dashboard/metrics` in a new `dashboard` package, guarded by `DASHBOARD_READ`, as intake accepted it without changes.
- One aggregate SQL query over `ORIGINAL` decisions in `[from, to)` gives the count, the verdict counts, p50/p95/p99 latency and the degraded rate.
- Open cases, the `ACTIVE` model and three alerts come from code that already exists: `FraudCaseRepository`, `ModelRegistry`, `ScoringStatus`, `ScoringHealth` and `OnlineStoreStatus`.
- Small additions outside the package: public `ModelRegistry` lookups, so the model mapping is shared with `GET /models`, and a "no active model since" timestamp in `ScoringHealth` for the alert's `at`.
- New `DashboardMetricsTests` covers issue criteria 1 to 4. AGENTS.md gets a Dashboard bullet.

## Context
- **Contract.** `<main checkout>/../monedasegura-infra/docs/api/decision-api.yaml`:
  - The operation is `/dashboard/metrics` (`getDashboardMetrics`, `x-required-permission: DASHBOARD_READ`). Its query params are `from` and `to`, both optional `date-time`. It answers 200, 401 or 403.
  - The response schema is `components.schemas.DashboardMetrics`. The required fields are `from, to, decisions, verdicts{APPROVE,REVIEW,BLOCK}, latencyMs{p50,p95,p99}, degradedRate, activeModel, alerts`. `openCases` is listed in the properties but not in `required`.
  - Each alert has `type` (enum `QUALITY_GATE_FAILED | SCORING_UNAVAILABLE | REDIS_UNAVAILABLE`), `message` and `at`.
  - `docs/MVP_PLAN.md` §3 lists the dashboard under Should.
- **Permission.** `DASHBOARD_READ` already exists in `rbac.PermissionCode` and is seeded in `V2__seed_rbac_and_rules.sql` for ANALYST, RISK_LEAD, DATA_SCIENTIST and AUDITOR. No migration is needed.
- **Decisions.** The `decision` table is in `src/main/resources/db/migration/V1__schema.sql`. Its columns are `kind` (`ORIGINAL|REEVALUATION`), `verdict`, `degraded`, `latency_ms integer`, `decided_at timestamptz`. The entity is `decision.Decision` and the repository is `decision.DecisionRepository`. Existing SQL binds `Instant`s through `feature.FeatureSql.utc(...)`, which turns them into `OffsetDateTime`.
- **Cases.** The repository is `cases.FraudCaseRepository` and the statuses are in `cases.CaseStatus` (`OPEN, IN_REVIEW, RESOLVED`).
- **Models.**
  - `model.ModelRegistry.describe(ModelVersion)` is package-private and maps a row to `model.ModelVersionResponse`, including `qualityGate` parsed from `metrics_json.qualityGate`. `GET /models` uses it through `ModelRegistry.list()`.
  - `model.ModelVersionRepository` has `findFirstByStatusOrderByTrainedAtDesc` and `findAllByOrderByTrainedAtDesc`.
  - `ModelVersionResponse.QualityGate` has `passed` and `checks[]{name, passed, detail}`.
- **Scoring state.**
  - `scoring.ScoringStatus` is a bean. It exposes `state()` (the Resilience4j `CircuitBreaker.State`) and `lastStateChangeAt()`.
  - `scoring.ScoringHealth` is a bean that holds the last `/health` `Snapshot(status, activeModel, checkedAt)`. Every value is null before the first check. A failed check is recorded as `UNREACHABLE` with `activeModel` null.
  - `model.ModelSync.sync()` is the only writer of `ScoringHealth`.
- **Redis state.** `feature.OnlineStoreStatus` is a `@Component` with `status()`, which returns `AVAILABLE | REBUILDING | UNAVAILABLE`.
- **Errors.** `web.ApiExceptionHandler` extends `ResponseEntityExceptionHandler`, so an unparseable typed `@RequestParam` already becomes a 400 problem+json. `web.FieldValidationException(List<Item>)` gives a 400 with the `errors` array. `AccessDeniedException` from `@PreAuthorize` becomes a 403.
- **Test helpers.**
  - `rbac.TestAuth` (`@Import(TestAuth.class)`, `createUser(RoleCode...)`).
  - `TestcontainersConfiguration`.
  - `cases.CaseFixtures`, which inserts customers, transactions, decisions and cases through `JdbcClient`. Its `decision(...)` always writes ORIGINAL with latency 42 at `NOW`.
  - `model.ModelFixtures`, whose `METRICS_WITH_GATE` is a failed gate with `RECALL_NOT_WORSE` failing. It is package-private in `model`.

## Requirements
1. Create the package `com.monedasegura.decision.dashboard` with a `@RestController` mapping `GET /dashboard/metrics` (served under `/api/v1` like the other controllers), annotated `@PreAuthorize("hasAuthority('DASHBOARD_READ')")`.
2. `from` and `to` are optional `@RequestParam`s, parsed as ISO 8601 date-times with offset (`OffsetDateTime` with `@DateTimeFormat(iso = DATE_TIME)`).
   - When omitted, `to` is now and `from` is `to` minus 24 h.
   - If `from` is strictly after `to`, the response is 400 `application/problem+json`. Throw `web.FieldValidationException` with an item for field `from`.
   - An unparseable value is also a 400.
   - `from == to` is allowed and gives an empty window.
3. The response echoes the `from` and `to` actually used, serialized as ISO 8601 instants.
4. The decision stats come from exactly one native SQL query on `decision`:
   - It filters on `kind = 'ORIGINAL'`, `decided_at >= :from` and `decided_at < :to`.
   - The bounds are bound as parameters, never concatenated.
   - It returns the total count, `count(*) FILTER (WHERE verdict = ...)` for each verdict, `count(*) FILTER (WHERE degraded)` and `percentile_cont(0.5|0.95|0.99) WITHIN GROUP (ORDER BY latency_ms)`.
5. Mapping of the stats:
   - `decisions` is the count.
   - `verdicts` always has the keys `APPROVE`, `REVIEW` and `BLOCK`, each 0 when absent.
   - `latencyMs.p50/p95/p99` are the percentiles rounded to the nearest integer (`Math.round`), or 0 when there are no decisions (percentile_cont returns NULL then).
   - `degradedRate` is degraded / decisions as a double, or 0 when there are no decisions.
6. `openCases` is the number of `fraud_case` rows whose status is `OPEN` or `IN_REVIEW`, not limited by the window. Add a count method to `FraudCaseRepository`, for example `countByStatusIn(Collection<CaseStatus>)`.
7. `activeModel` is the `ACTIVE` model version mapped by the same `ModelRegistry.describe`, or JSON `null` when there is none. The key is always present. Add public `@Transactional(readOnly = true)` methods to `model.ModelRegistry` so the dashboard never duplicates the mapping:
   - `Optional<ModelVersionResponse> active()`
   - `Optional<ModelVersionResponse> newest()`, for the newest version by `trained_at`.
8. `alerts` is always present (`[]` when nothing is wrong). Each alert is `{type, message, at}` with an English `message`. Order the alerts `QUALITY_GATE_FAILED`, `SCORING_UNAVAILABLE`, `REDIS_UNAVAILABLE`, at most one of each type:
   - **`QUALITY_GATE_FAILED`.** Raised when the newest model version is `CANDIDATE` and its stored `qualityGate.passed` is false.
     - `at` is its `trainedAt`.
     - The message names the version and every failed check's name, for example `Quality gate failed for v3: RECALL_NOT_WORSE`.
     - There is no alert when the newest version has no stored gate, or when it is not a CANDIDATE.
   - **`SCORING_UNAVAILABLE`.** Raised when `ScoringStatus.state()` is `OPEN`, or when the last `ScoringHealth` snapshot was taken (`checkedAt` not null) and reports `activeModel` null. This covers `UNREACHABLE`.
     - `at` comes from the states that apply: `ScoringStatus.lastStateChangeAt()` when the breaker is OPEN, and the "no active model since" instant from requirement 9 when health reports no model. When both apply, use the earlier one.
     - The message says why, for example `The scoring circuit breaker is open` or `The scoring-service has no active model`.
     - Before the first health check, the health part does not raise an alert.
   - **`REDIS_UNAVAILABLE`.** Raised when `OnlineStoreStatus.status()` is `UNAVAILABLE`.
     - `at` is the request time ("now"), because `OnlineStoreStatus` does not track when the state began.
     - The message is for example `The Redis online feature store is unavailable`.
9. Extend `scoring.ScoringHealth` to track since when the scoring-service has had no active model:
   - When `record` is called with `activeModel == null` and the previous snapshot had a model, or there was no previous check, set `noActiveModelSince = checkedAt`.
   - Keep the earlier value while consecutive checks keep reporting none.
   - Clear it when a model is reported.
   - Expose it through the `Snapshot` record, for example `Instant noActiveModelSince`. Existing callers of `record(...)` and `snapshot()` keep working unchanged.
10. Response DTOs are Java records in `dashboard` (camelCase JSON) and reuse `model.ModelVersionResponse` for `activeModel`. The endpoint only reads data: no writes, no caching.
11. Add `src/test/java/com/monedasegura/decision/dashboard/DashboardMetricsTests.java`, a `@SpringBootTest` with `TestcontainersConfiguration` and `@Import(TestAuth.class)`, covering the acceptance criteria below.
    - Decisions are inserted with SQL, through a fixture that can set `kind`, `verdict`, `degraded`, `latency_ms` and `decided_at`. Extending `cases.CaseFixtures` is fine.
    - Use explicit windows far from the data other tests insert, so shared-database rows never affect the counts.
    - Force the breaker and Redis states by replacing `ScoringStatus` and `OnlineStoreStatus` with `@MockitoBean` stubs, or with an equivalent that needs no running Redis or scoring-service.
    - Set the health state with `ScoringHealth.record(...)`.
    - Model rows are inserted with SQL into `model_version`, after deleting the existing rows as `ModelFixtures` does.
12. Add a unit test for the `ScoringHealth` "no active model since" tracking, in the existing `ModelSyncTests` or a new `scoring` test.
13. Update `AGENTS.md`, section "This repo", with a **Dashboard** bullet:
    - `dashboard` serves `GET /dashboard/metrics`.
    - The decision stats are one aggregate query over ORIGINAL decisions in `[from, to)`.
    - The model data comes from `model.ModelRegistry.active()` and `newest()`.
    - The alerts read `ScoringStatus`, `ScoringHealth` and `OnlineStoreStatus`.
    - Tests use explicit windows.

## Acceptance criteria
1. Seed 10 ORIGINAL decisions in a test window:
   - Verdicts: 6 APPROVE, 3 REVIEW, 1 BLOCK.
   - Exactly 2 have `degraded = true`.
   - Latencies are 10, 20, …, 100.
   - Also seed one REEVALUATION in the same window.

   `GET /api/v1/dashboard/metrics?from=..&to=..` as an ANALYST returns 200 with `decisions` 10, `verdicts` `{APPROVE:6, REVIEW:3, BLOCK:1}`, `latencyMs.p50` 55 (±1) and `degradedRate` 0.2. The REEVALUATION is not counted. Verify with `DashboardMetricsTests`.
2. Decisions at `decided_at == to`, and decisions before `from`, are excluded. A decision at `decided_at == from` is included. Verify with `DashboardMetricsTests`.
3. For a window with no decisions, the response has `decisions` 0, all three verdict keys at 0, `p50`, `p95` and `p99` at 0, and `degradedRate` 0. Verify with `DashboardMetricsTests`.
4. Without `from` and `to`, the response's `to` is within a few seconds of now and `from` is exactly 24 h before `to`. Verify with `DashboardMetricsTests`.
5. `from` later than `to` gives 400 with content type `application/problem+json`. An unparseable `from` also gives 400. Verify with `DashboardMetricsTests`.
6. An ANALYST gets 200. A user created with `TestAuth.createUser()` and no roles gets 403. A request without a token gets 401. Verify with `DashboardMetricsTests`.
7. `openCases` equals the number of OPEN plus IN_REVIEW cases. A RESOLVED case is not counted, and a case outside the time window is counted. Verify with `DashboardMetricsTests`, asserting against a count you control, for example after deleting the cases.
8. With an ACTIVE model row, `activeModel` has that version's `id`, `version` and `status: "ACTIVE"`, the same as its entry in `GET /api/v1/models`. With no ACTIVE row, `activeModel` is JSON `null`. Verify with `DashboardMetricsTests`.
9. With the newest model a CANDIDATE whose stored gate failed (the `ModelFixtures.METRICS_WITH_GATE` shape), `alerts` contains exactly one `QUALITY_GATE_FAILED`. Its `at` equals the candidate's `trained_at`, and its `message` contains `RECALL_NOT_WORSE`. Verify with `DashboardMetricsTests`.
10. With the breaker state OPEN, `alerts` contains one `SCORING_UNAVAILABLE`. With the breaker CLOSED but a recorded health snapshot with no active model, `alerts` also contains one `SCORING_UNAVAILABLE`. Verify with `DashboardMetricsTests`.
11. With `OnlineStoreStatus` UNAVAILABLE, `alerts` contains one `REDIS_UNAVAILABLE`. Verify with `DashboardMetricsTests`.
12. With the breaker CLOSED, health reporting a model, Redis AVAILABLE and the newest model not a failed CANDIDATE, `alerts` is `[]`. Verify with `DashboardMetricsTests`.
13. Several health records with no model keep the first `noActiveModelSince`, and a record with a model clears it. Verify with the new `ScoringHealth` unit test.
14. The stats come from a single query: `grep -c "percentile_cont" src/main/java/com/monedasegura/decision/dashboard/*.java` shows the three percentiles in one SQL string. The query concatenates no SQL; the bounds are bound parameters.
15. `AGENTS.md` contains a `**Dashboard.**` bullet in "This repo".

## Out of scope
- Charts, hourly or other time buckets, and any fields not in `DashboardMetrics`.
- PSI or drift alerts, push notifications (FCM), and caching the metrics.
- Tracking since when Redis has been unavailable (`OnlineStoreStatus` stays as it is, apart from being read).
- Changing `GET /models` behaviour or the `ModelVersionResponse` shape.
- Any new migration, index or permission. Any edit to `../monedasegura-infra/docs`.
- Touching `factory/checks.sh` or `factory/config.json`.

## Assumptions
- **`openCases` is always sent.** It is not in the contract's `required` list, but the issue asks for it and the app needs it.
- **`from` after `to` uses `FieldValidationException` on field `from`.** It is the repo's existing 400 path for checks that bean validation can't express. `from == to` is allowed, because only "after" is an error.
- **`REDIS_UNAVAILABLE.at` is the request time.** `OnlineStoreStatus` does not record when it became unavailable, and adding that is beyond what the issue asks.
- **`SCORING_UNAVAILABLE` is one alert, not two.** The enum has a single type. When both causes apply, `at` is the earlier "since", and before any health check only the breaker counts.
- **`ScoringHealth` gets a `noActiveModelSince` field.** The issue asks for `at` = "since when", and the snapshot only has the last `checkedAt`. This is the smallest way to know when the state began.
- **The `REBUILDING` Redis state raises no alert.** The issue names only UNAVAILABLE.
- **Percentiles are rounded half-up with `Math.round`.** The issue says "rounded to integers".
- **Tests mock `ScoringStatus` and `OnlineStoreStatus`.** Forcing a real breaker open or a real Redis outage would be slow and flaky, and AGENTS.md says the gate never needs the full stack.
