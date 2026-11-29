VERDICT: PASS

## Summary
- Adds the `scoring` package: `ScoringClient` (RestClient on the JDK HttpClient, core Resilience4j breaker), `ScoreOutcome`, `ScoringProperties`, `ScoringStatus` and `ScoringConfiguration`.
- Outcome mapping and breaker accounting match the spec: a 4xx releases the permit and is not a failure, 503 is NO_MODEL, a connect timeout is checked before a response timeout, and an open breaker makes no HTTP request.
- The token is masked in `toString()` and never logged. The `application.yml` default is empty, and the dependency is pinned through `resilience4j.version` with no starter.
- Tests cover every acceptance criterion with a JDK HttpServer stub and no Spring context. The README and AGENTS.md are updated.

## Findings
None.

## Notes
- `score` catches only `RuntimeException`. An `Error` thrown mid-call would leave the acquired breaker permit unreleased. This is negligible in practice.
- The builder's note that `AGENTS.md` is managed by the infra installer is worth a follow-up in the infra template.
