VERDICT: PASS

## Summary
- Adds `GET /models` (`MODEL_READ`) and `POST /models/{modelId}/activate` (`MODEL_TRAIN`). Both are gated by `hasAuthority`, never by role, and sit behind the authenticated `anyRequest()` filter chain.
- `ScoringModelClient` sends `X-Service-Token` from `ScoringProperties` (env `SCORING_SERVICE_TOKEN`). Logs and failure details carry only the exception type, never the token or a URL.
- Activation calls the scoring-service first and only changes the database after a 200. The transaction re-checks the status, so a scoring failure leaves the database unchanged.
- The response does not expose `artifactUri` or `artifactSha256`, and `UserRef` exposes only `id` and `fullName`.
- No new dependencies, no migration, no secrets committed. The test token and JWT secret are test-only values in test sources.

## Findings
None.

## Notes
- `ModelActivationService` puts the scoring-service's problem `detail`/`title` into the 409 `detail` returned to the caller. This is what the spec asks for. The caller is an authenticated DATA_SCIENTIST and the scoring-service is internal. Still, keep the scoring-service's problem details free of internal paths or bucket names, because they now reach the client.
- The spec accepts that two concurrent activations could leave two ACTIVE rows, since there is no lock or unique partial index. This is an integrity issue, not an access-control issue, and it can only be triggered by `MODEL_TRAIN` holders. `ModelSync` picks the newest ACTIVE row, which limits the impact. A later migration adding a unique partial index on `status = 'ACTIVE'` would close it.
- Activation is not written to an audit log (who activated which version). The spec doesn't require it, but it is worth adding when auditing lands, given that this action changes production scoring.
- Logs include model version strings and, on sync, the version the scoring-service reported. These are not personal data.
