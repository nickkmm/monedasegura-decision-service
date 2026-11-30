STATUS: READY

# Build: Add the dashboard metrics endpoint

## Summary
- New `GET /api/v1/dashboard/metrics` in the `dashboard` package, guarded by `DASHBOARD_READ`. The window `[from, to)` defaults to the last 24 h, and a `from` after `to` gives a 400.
- One aggregate native query over ORIGINAL decisions gives the count, the verdict counts, p50/p95/p99 latency and the degraded rate.
- `openCases`, `activeModel` (shared `ModelRegistry` mapping) and three ordered alerts (`QUALITY_GATE_FAILED`, `SCORING_UNAVAILABLE`, `REDIS_UNAVAILABLE`).
- `ScoringHealth.Snapshot` now carries `noActiveModelSince`.
- New `DashboardMetricsTests` (15 tests) and `ScoringHealthTests` (2 tests). Draft PR #45.

## Changes
- `src/main/java/com/monedasegura/decision/dashboard/DashboardController.java`: the endpoint.
  - It parses the optional `OffsetDateTime` params with ISO DATE_TIME.
  - The defaults are `to` = now and `from` = `to` - 24 h.
  - `from` after `to` throws `FieldValidationException` on field `from`.
- `.../dashboard/DashboardService.java`:
  - The single `DECISION_STATS` SQL text block, with `:from` and `:to` as bound `OffsetDateTime` parameters.
  - The stats mapping: `Math.round` percentiles, 0 when the window is empty.
  - `openCases`, `activeModel` and the alert logic. When the breaker is open and health reports no model, it gives one `SCORING_UNAVAILABLE` alert at the earlier instant.
- `.../dashboard/DashboardMetrics.java`: the response records. `Verdicts` uses the uppercase keys `APPROVE`, `REVIEW` and `BLOCK`, and there are `Latency`, `Alert` and `AlertType` types.
- `.../scoring/ScoringHealth.java`: a 4th component on `Snapshot`, `noActiveModelSince`, set atomically in `record`. It is set on the first check with no model, kept across further checks with no model, and cleared when a model is reported. The `record(...)` signature is unchanged.
- `.../model/ModelRegistry.java`: public `@Transactional(readOnly = true)` `active()` and `newest()`, both mapped through `describe`.
- `.../model/ModelVersionRepository.java`: `findFirstByOrderByTrainedAtDesc()`.
- `.../cases/FraudCaseRepository.java`: `countByStatusIn(Collection<CaseStatus>)`.
- `src/test/java/.../cases/CaseFixtures.java`: a `decision(transactionId, kind, verdict, degraded, latencyMs, decidedAt)` overload.
- `src/test/java/.../dashboard/DashboardMetricsTests.java`: the acceptance tests. They use windows in 2031 to 2034, mock `ScoringStatus` and `OnlineStoreStatus` with `@MockitoBean`, and set health through `ScoringHealth.record`.
- `src/test/java/.../scoring/ScoringHealthTests.java`: a unit test for `noActiveModelSince`.
- `AGENTS.md`: a **Dashboard.** bullet at the end of "This repo", inside the factory markers.

## Acceptance criteria
1. [x] 10 ORIGINAL decisions (6/3/1, 2 degraded, latencies 10 to 100) plus 1 REEVALUATION give `decisions` 10, verdicts 6/3/1, p50 in 54 to 56 and `degradedRate` 0.2: `DashboardMetricsTests.countsTheOriginalDecisionsOfTheWindow` passes.
2. [x] A decision at `from` is included, one at `from` - 1 ms is excluded and one at `to` is excluded: `theWindowIncludesFromAndExcludesTo` passes.
3. [x] An empty window gives all zeros (checked both for a 1 h window and for `from == to`): `anEmptyWindowIsAllZeros` passes.
4. [x] Without bounds, `to` is within 5 s of now and `from` is exactly `to` - 24 h: `withoutBoundsTheWindowIsTheLast24Hours` passes.
5. [x] `from` after `to` gives 400 problem+json with an `errors[0].field` of `from`, and `from=yesterday` gives 400 problem+json: `fromAfterToOrAnUnparseableFromIsABadRequest` passes.
6. [x] An ANALYST gets 200, a user with no roles gets 403 and a request with no token gets 401 (all problem+json): `needsDashboardRead` passes.
7. [x] After deleting the cases and adding OPEN, IN_REVIEW and RESOLVED cases opened outside the window, `openCases` is 2: `openCasesCountsOpenAndInReviewWhateverTheWindow` passes.
8. [x] `activeModel` is JSON `null` (the key is present) with no rows. With an ACTIVE row it equals that row's `GET /models` entry, node for node: `activeModelIsTheActiveVersionAsGetModelsShowsIt` passes.
9. [x] With the newest model a CANDIDATE with the failed gate, there is exactly one `QUALITY_GATE_FAILED` alert. Its `at` equals `trained_at`, and its message contains `v3` and `RECALL_NOT_WORSE` but not the passing checks: `aFailedGateOnTheNewestCandidateRaisesOneAlert` passes.
10. [x] Breaker OPEN gives one `SCORING_UNAVAILABLE` at `lastStateChangeAt`. With the breaker CLOSED and two checks with no model, there is one alert at the first check. With both causes, there is one alert at the earlier time. `anOpenBreakerRaisesScoringUnavailable`, `aHealthCheckWithNoActiveModelRaisesScoringUnavailable` and `bothScoringCausesGiveOneAlertAtTheEarlierTime` pass.
11. [x] Redis UNAVAILABLE gives one `REDIS_UNAVAILABLE` whose `at` is the request time: `anUnavailableRedisRaisesRedisUnavailable` passes. The order of all three types is checked by `alertsAreOrderedByType`.
12. [x] With everything healthy, `alerts` is `[]`. This holds for a passed-gate CANDIDATE with Redis REBUILDING, and for a failed gate on a non-CANDIDATE: `nothingWrongMeansNoAlerts` passes.
13. [x] Repeated checks with no model keep the first `noActiveModelSince`, and a check with a model clears it: `ScoringHealthTests.keepsTheFirstCheckWithNoModelUntilAModelIsReported` passes.
14. [x] `grep -c "percentile_cont" src/main/java/com/monedasegura/decision/dashboard/*.java` prints 0, 0 and 3: all three are in `DashboardService.DECISION_STATS`, one constant text block with no concatenation, and `from` and `to` are bound with `.param("from"/"to", ...)`.
15. [x] `AGENTS.md` has a `- **Dashboard.**` bullet at the end of "This repo".

## Validation
- `./mvnw -B -q test -Dtest='DashboardMetricsTests,ScoringHealthTests,ModelSyncTests,ModelRegistryTests'`: passed (15 + 2 + 5 + 7 tests).
- `bash <main checkout>/factory/checks.sh` (`./mvnw -B verify`): passed, BUILD SUCCESS, 290 tests, 0 failures, 0 errors.
- `git status --porcelain`: empty after the commits.

## Log
### Round 1
- Implemented spec.md in four commits:
  - `ScoringHealth` tracks since when there has been no active model.
  - The model and case lookups.
  - The dashboard endpoint and its tests.
  - The AGENTS.md bullet.
- I first appended the AGENTS.md bullet after the `<!-- factory:end -->` marker by mistake. I moved it inside the managed "This repo" list before committing.
- The gate passed. I pushed the branch and opened draft PR #45 against `develop`.
