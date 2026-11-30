VERDICT: PASS

## Summary
- Adds the read-only `GET /api/v1/dashboard/metrics`, guarded by `@PreAuthorize("hasAuthority('DASHBOARD_READ')")`. It checks a permission, not a role, as the contract's `x-required-permission` asks.
- The decision stats come from one constant native SQL text block. `from` and `to` are bound parameters, and no SQL is concatenated.
- The response holds aggregates only: counts, percentiles, rates, the active model and alert texts. It has no customer data, no tokens and no internal error text.
- `ScoringHealth` gains a `noActiveModelSince` timestamp, updated atomically. Nothing else in the change touches auth, JWT, payments, secrets or dependencies.
- Tests cover 401 with no token, 403 for a user with no roles and 200 for an ANALYST.

## Findings
None.

## Notes
- `activeModel` reuses `ModelVersionResponse`, including `trainedBy` (`UserRef`: id and fullName). Every role seeded with `DASHBOARD_READ` (ANALYST, RISK_LEAD, DATA_SCIENTIST, AUDITOR) already has `MODEL_READ` in `V2__seed_rbac_and_rules.sql`. So no new reader sees model data that `GET /models` doesn't already show them. If a future role gets `DASHBOARD_READ` without `MODEL_READ`, it will see the active model's metadata. That matches the contract (`activeModel` refs `ModelVersion`), but it is worth keeping in mind.
- The `[from, to)` window has no upper bound. An authenticated caller can ask for a multi-year range, which makes `percentile_cont` scan and sort every ORIGINAL decision in it. The endpoint needs `DASHBOARD_READ`, only reads, and the contract sets no limit, so this does not block. A maximum window or a rate limit could be added later if the decision table grows large.
- `DashboardService.scoringUnavailable()` uses `scoringStatus.lastStateChangeAt()` without a null check when the breaker is OPEN. This is a robustness point, not a security one: a null there would surface as a generic 500 through the existing handler.
- No new dependencies, migrations or config, and no secrets or `.env`/`DEPLOY_*`/`S3_*` values in the diff.
