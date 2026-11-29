VERDICT: PASS

## Summary
- Adds a `scoring` package with an outbound client for `POST /score` that runs behind a core Resilience4j circuit breaker. It adds no endpoints, so there is no new inbound attack surface.
- `SCORING_SERVICE_TOKEN` comes only from the environment, and its committed default is empty. It is sent as `X-Service-Token`, masked in `ScoringProperties.toString()`, and kept out of logs and exception messages.
- The request body is built from `FeatureVector`, which only accepts the 19 catalog keys, so `scenario` and `source` can't be sent.
- The new dependency, `resilience4j-circuitbreaker` 2.4.0, is maintained, needed and pinned through a property. The Spring Boot starter and AOP are not added.

## Findings
None.

## Notes
- `ScoringClient.java:52`: the token is set as a default header for every request this `RestClient` makes. That is fine while the client only calls the configured `base-url`. A later task that adds calls to other hosts on this client should not reuse it as is. The JDK `HttpClient` default (`Redirect.NEVER`) means a redirect can't forward the token to another host. Keep that default.
- `ScoringClient.java:77-87`: the logs record only the transaction id, the HTTP status or reason, and the exception class name. They do not log `ex.getMessage()`, which for `HttpClientErrorException` can contain the response body. Keep it that way.
- An empty token is still sent as an empty `X-Service-Token` header. The scoring-service will answer 401, which is logged at ERROR and does not trip the breaker. That is acceptable and documented in the README. A startup warning when the token is empty could help operators, but the spec puts that out of scope.
- The test token `test-only-scoring-token-4f1c` is a dummy value that exists only in the test source. No `.env`, `DEPLOY_*` or `S3_*` values are committed.
- The test stub binds to the loopback address only.
