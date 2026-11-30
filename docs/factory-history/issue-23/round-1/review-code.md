VERDICT: PASS

## Summary
- Adds `GET /dashboard/metrics` in a new `dashboard` package, guarded by `DASHBOARD_READ`. It has optional `from` and `to` params, a 24 h default window, and a 400 when `from` is after `to`.
- The decision stats come from one parameterised aggregate SQL query over ORIGINAL decisions in `[from, to)`. It uses `FILTER` counts and three `percentile_cont` calls, and zero or NULL cases map to 0.
- Open cases, the active model and the alerts reuse existing code. `ModelRegistry.active()` and `newest()`, `FraudCaseRepository.countByStatusIn`, `ScoringStatus` and `OnlineStoreStatus` are used as they are.
- `ScoringHealth` now tracks `noActiveModelSince` correctly: the first value is kept across consecutive no-model checks and cleared when a model is reported.
- `DashboardMetricsTests` and `ScoringHealthTests` cover the acceptance criteria, and AGENTS.md has the Dashboard bullet. `checks.md` shows the gate passed.

## Findings
None.

## Notes
- In `DashboardService.scoringUnavailable`, `since` and `openedAt` are dereferenced when both causes apply. `noActiveModelSince` is always set once `checkedAt` is non-null, so that is safe. `lastStateChangeAt()` is assumed non-null when the breaker is OPEN, as it is for the real `ScoringStatus`.
- `ScoringHealth.record` uses `updateAndGet` with a pure lambda, so it is safe under concurrent calls.
