VERDICT: PASS

## Summary
- Adds GET /models and POST /models/{id}/activate with the right permissions (MODEL_READ and MODEL_TRAIN). The mapping runs in a read-only transaction, so the lazy trainedBy loads with open-in-view off.
- ModelActivationService calls the scoring-service outside any DB transaction. A single transaction then re-checks CANDIDATE, retires every other ACTIVE row and activates the candidate. A scoring failure becomes a 409 with the failure detail and leaves the DB untouched.
- ScoringModelClient never throws and returns typed results. It uses 5 s, 30 s and 120 s read timeouts and a package-private test constructor. It skips the circuit breaker and does not log the token.
- ModelSync and ScoringHealth are always beans. The scheduler and @EnableScheduling sit in ModelSyncScheduling behind scoring.model-sync.enabled, which is true in main and false in the test config.
- The tests (registry, sync, client mapping) and the AGENTS.md Models bullet match the spec. checks.md reports GATE: PASS. Four short commits and no stray files.

## Findings
None.

## Notes
- ModelVersionResponse.Metrics uses primitive doubles. A metrics_json missing prAuc, precision or recall would map to 0 and not fail. The contract requires these fields, so this is acceptable.
- featureImportance would serialize as null if absent from metrics_json. The spec says it is always present, but real rows always carry it.
- The ModelSync cast `(HealthOutcome.Reported) health` is safe because the outcome type is sealed.
- The concurrent-activation race is the accepted assumption in the spec.
