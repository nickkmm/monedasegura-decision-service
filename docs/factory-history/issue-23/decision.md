ESCALATE

## Summary
- Adds the read-only `GET /api/v1/dashboard/metrics` in a new `dashboard` package, guarded by `hasAuthority('DASHBOARD_READ')`.
- One parameterised aggregate query over ORIGINAL decisions in `[from, to)` gives the counts, p50/p95/p99 and the degraded rate. Open cases, the active model and three alerts come from existing beans.
- Small additions outside the package: `ModelRegistry.active()/newest()`, `FraudCaseRepository.countByStatusIn`, and `ScoringHealth.Snapshot.noActiveModelSince`.
- Round 1 gate passed (290 tests, 0 failures), and the code and security reviews both PASS with no findings.
- Escalated only because a person always merges in this project. Recommendation: merge.

## Why
Every spec criterion is met. The build evidence matches the code, and I checked the stats query, the window bounds, the alert logic and the main test myself. The change stays inside intake's Scope and hits none of the project's "check first" triggers: no migration, env var, compose, dependency, JWT or permission change, and it adds no field the contract lacks.

## Acceptance criteria
1. 10 ORIGINAL decisions (6/3/1, 2 degraded, latencies 10..100) plus a REEVALUATION give 10, 6/3/1, p50 55±1 and degradedRate 0.2: met. I read `countsTheOriginalDecisionsOfTheWindow`, and the SQL filters `kind = 'ORIGINAL'`. percentile_cont(0.5) over 10..100 is 55.
2. A decision at `from` is included, and decisions before `from` or at `to` are excluded: met. The query uses `decided_at >= :from AND decided_at < :to`, and `theWindowIncludesFromAndExcludesTo` tests it.
3. An empty window is all zeros: met. NULL percentiles map to 0, and the code guards against dividing by zero. `anEmptyWindowIsAllZeros` covers a 1 h window and `from == to`.
4. Without parameters the window is the last 24 h: met. The controller defaults are tested by `withoutBoundsTheWindowIsTheLast24Hours`.
5. `from > to` or an unparseable `from` gives 400 problem+json: met (`FieldValidationException` on `from`, plus a test).
6. ANALYST gets 200, a user with no roles gets 403, no token gets 401: met (`needsDashboardRead`).
7. `openCases` counts OPEN plus IN_REVIEW and ignores the window: met (`countByStatusIn`, plus a test).
8. `activeModel` matches its `GET /models` entry, or is null: met. Both use the same `ModelRegistry.describe`, and the test compares them node for node.
9. A failed gate on the newest CANDIDATE gives one `QUALITY_GATE_FAILED` alert, with `at` = trained_at and a message naming `RECALL_NOT_WORSE`: met.
10. An OPEN breaker gives `SCORING_UNAVAILABLE`, and so does health with no model: met. When both apply there is one alert at the earlier time. `lastStateChangeAt` is never null: it starts at `Instant.now()`.
11. Redis UNAVAILABLE gives `REDIS_UNAVAILABLE`: met.
12. With nothing wrong, `alerts` is `[]`: met.
13. `ScoringHealth` keeps the first `noActiveModelSince` and clears it when a model is reported: met (`ScoringHealthTests`, and the `updateAndGet` logic I read).
14. The stats come from one query with bound parameters: met. All three `percentile_cont` calls are in one constant text block, and the bounds go in through `.param`.
15. AGENTS.md has a `**Dashboard.**` bullet: met.

## For the human
Recommendation: merge

- None of the project's "check first" triggers apply: no migration, env var, `docker-compose.yml`, dependency, JWT, permission or scoring-token change. The endpoint only reads data.
- One small mismatch with the contract to note, not a blocker: the issue asks for a 400 when `from > to`, but `decision-api.yaml` lists only 200, 401 and 403 for `/dashboard/metrics`. You could add a `400` response to the contract in `monedasegura-infra`.
- Spec assumptions you may want to confirm (behaviour, not business decisions): `REDIS_UNAVAILABLE.at` is the request time, a `REBUILDING` Redis raises no alert, and `openCases` is always sent.
- Optional later work from the security review: there is no cap on the window length, so a multi-year range scans every decision in it.
- Files to look at: `src/main/java/com/monedasegura/decision/dashboard/DashboardService.java`, `src/main/java/com/monedasegura/decision/dashboard/DashboardController.java`, `src/main/java/com/monedasegura/decision/scoring/ScoringHealth.java`, `src/test/java/com/monedasegura/decision/dashboard/DashboardMetricsTests.java`.
