VERDICT: PASS

## Summary
- Adds `RetrainingService.run` with a non-blocking lock, version numbering from the highest `v<n>`, a retrain call outside any transaction, a CANDIDATE insert and the three-check quality gate. A passing gate activates the candidate.
- Adds `TrainingSetBuilder` with one fetch-join query for resolved cases and paged, cached seed rows with point-in-time features. Every row goes through `FeatureVector.of`.
- Adds the three triggers (`POST /models/retrain` with `MODEL_TRAIN`, the 02:00 Bogota cron and the async bootstrap), `ServiceUnavailableException` mapped to 503, and the properties and config.
- AGENTS.md is updated and the tests cover the acceptance criteria. The checks passed, and I found no bugs or spec gaps.

## Findings
None.

## Notes
- `RetrainingService.number()` throws an NPE if the active row has no `prAuc` or `recall` in its `metricsJson`, for example a hand-inserted ACTIVE row. Rows from the retraining flow always have them, so this isn't blocking.
- The version is computed before the long retrain call. That is safe because of the lock, and the scoring-service 409 covers any race with another instance.
