STATUS: READY

# Build: Scoring-service client with timeout and circuit breaker

## Summary
- New `scoring` package. `ScoringClient.score(UUID, FeatureVector)` calls `POST /score` through `RestClient` on the JDK `HttpClient`, with a 150 ms response timeout and a 100 ms connect timeout, behind a core Resilience4j circuit breaker.
- The client never throws. It returns `ScoreOutcome` (`Scored` or `Unavailable(TIMEOUT | CIRCUIT_OPEN | NO_MODEL | ERROR)`), and 4xx answers do not trip the breaker.
- `ScoringStatus` exposes the breaker state and the time of its last change. `ScoringConfiguration` wires the client and the status bean on one shared breaker.
- `resilience4j-circuitbreaker` 2.4.0 is pinned through `resilience4j.version`. The README and AGENTS.md document the settings and the client.
- Draft PR #33. Round 1: first build.

## Changes
- `pom.xml`: adds the `resilience4j.version` property (2.4.0, the latest on Maven Central) and the `io.github.resilience4j:resilience4j-circuitbreaker` dependency. There is no starter.
- `src/main/resources/application.yml`: adds the `scoring.*` block with the defaults from Requirement 2 (`base-url: ${SCORING_SERVICE_URL:http://localhost:8000}`, `token: ${SCORING_SERVICE_TOKEN:}`, the timeouts and the breaker settings).
- `scoring/ScoringProperties.java`: a `@ConfigurationProperties("scoring")` record with a nested `Breaker` record. A null token becomes `""`, and `toString()` prints `token=****`.
- `scoring/ScoreOutcome.java`: a sealed interface with the `Scored` and `Unavailable` records and the `Reason` enum (`ScoreOutcome.Reason`).
- `scoring/ScoreRequest.java` and `scoring/ScoreResponse.java`: package-private records for the scoring-api.yaml bodies. The request holds the `FeatureVector`.
- `scoring/ScoringClient.java`:
  - Public constructor `ScoringClient(ScoringProperties)`. It builds an HTTP/1.1 JDK `HttpClient` with `connectTimeout`, a `JdkClientHttpRequestFactory` whose read timeout is `score-timeout`, and a `RestClient` with the base URL and a default `X-Service-Token` header. It also builds one COUNT_BASED `CircuitBreaker` and its `ScoringStatus`.
  - `score` acquires a breaker permission (`CIRCUIT_OPEN` without an HTTP request when it is refused), sends `POST /score` with `Content-Type: application/json`, then records the outcome on the breaker.
  - A 200 records `onSuccess` with the duration, so slow calls still count as slow.
  - A 4xx calls `releasePermission` and is logged at ERROR with the status and the transaction id.
  - Any other `RuntimeException` records `onError` and is mapped to a reason: 503 is `NO_MODEL`, and `HttpConnectTimeoutException` is checked before `HttpTimeoutException` in the cause chain, so a connect timeout is `ERROR` and a response timeout is `TIMEOUT`. Everything else is `ERROR`, including a 200 with a missing or unparseable body.
  - Logs carry only the transaction id, the status or reason and the exception class, never the token.
- `scoring/ScoringStatus.java`: `state()` and `lastStateChangeAt()`. The time is set when the status is created (together with the breaker) and then updated from the breaker's state-transition event.
- `scoring/ScoringConfiguration.java`: `@Configuration` with `@EnableConfigurationProperties(ScoringProperties.class)`. The `ScoringClient` bean is the client, and the `ScoringStatus` bean is `client.status()`, so both share the breaker.
- `src/test/java/.../scoring/ScoringClientTests.java`: 11 tests against a JDK `HttpServer` stub on an ephemeral loopback port. The stub can answer OK, SLOW (sleeps 1 s), NO_ANSWER, 503, 500, 400 or an unparseable 200, and it records the request count, method, path, headers and body.
  - Breaker timings in the tests: 300 ms open, 3 half-open calls.
  - A `@BeforeAll` warm-up with long timeouts loads the HTTP client and Jackson classes first. Without it, the first call in a cold JVM took longer than 150 ms and timed out.
  - The tests use no Spring context and no Testcontainers.
- `README.md`: documents `SCORING_SERVICE_URL` and `SCORING_SERVICE_TOKEN`.
- `AGENTS.md`: adds the "Scoring" bullet under "This repo". Note: that block is marked as managed by `monedasegura-infra factory/bin/install`. The spec asked for the edit here, so the same bullet may also need to go into the infra template, or a reinstall will drop it.

## Acceptance criteria
1. [x] A 200 returns `Scored(0.93, "v3", 4)` and the request is correct: `okReturnsTheScoreAndSendsTheTokenAndTheFeatures` passes. It asserts one request, `POST` to `/score`, `X-Service-Token` equal to the test token, `Content-Type` `application/json`, top-level keys exactly `transactionId` and `features`, and `features` keys exactly `FeatureCatalog.vectorNames()` (19 keys, no `scenario` or `source`).
2. [x] A 1 s sleep returns `TIMEOUT` in under 300 ms: `slowAnswerTimesOutWithinTheScoreTimeout` passes. It warms up the client with one call, then asserts the outcome and that the elapsed time is under 300 ms. `noAnswerTimesOut` covers a stub that never answers.
3. [x] 503 returns `NO_MODEL`, 500 returns `ERROR` and a closed port returns `ERROR`, and none of them throws: `serviceUnavailableMeansNoModel`, `serverErrorIsAnError` and `closedPortIsAnError` pass. `unparseableOkIsAnErrorThatCountsAsAFailure` also checks that ten unparseable 200s open the breaker.
4. [x] A 400 returns `ERROR` and does not trip the breaker: `badRequestIsAnErrorThatDoesNotTripTheBreaker` passes. After 10 calls that all get a 400, the stub saw 10 requests and the state is `CLOSED`. The captured output contains `status 400` and the transaction id, and never the token.
5. [x] Ten failures open the breaker: `failuresOpenTheBreakerAndThenNoRequestIsSent` passes. Five 503s and five 500s give state `OPEN`, with `lastStateChangeAt()` after its initial value. The next call returns `CIRCUIT_OPEN` and the request count stays at 10.
6. [x] The breaker closes again after half-open: `successfulHalfOpenCallsCloseTheBreaker` passes. After the 300 ms open duration (the test sleeps 400 ms) with the stub on 200, three calls return `Scored` and the state is `CLOSED`.
7. [x] `grep -rn "SCORING_SERVICE_TOKEN" src/main` shows only `application.yml:44: token: ${SCORING_SERVICE_TOKEN:}` and a Javadoc mention, so there is no non-empty default. The other Requirement 2 defaults are in `application.yml`.
8. [x] `pom.xml` lines 31 and 63-65 declare `resilience4j-circuitbreaker` with `${resilience4j.version}`, and there is no starter. `DecisionServiceApplicationTests` passed in `checks.sh` with the empty token and no scoring-service running.
9. [x] The README paragraph documents `SCORING_SERVICE_URL` and `SCORING_SERVICE_TOKEN`, and AGENTS.md has the "Scoring" bullet (see the diff in commit 8349efd).

## Validation
- `./mvnw -B test -Dtest=ScoringClientTests`: passed (11 tests) three times in a row.
- `bash factory/checks.sh` (`./mvnw -B verify`): passed, 63 tests, BUILD SUCCESS.
- `grep -rn "SCORING_SERVICE_TOKEN" src/main`: no non-empty default.
- `toStringMasksTheToken` (unit test): `ScoringProperties.toString()` masks the token.

## Log
### Round 1
- Built the `scoring` package, the properties, the dependency, the tests and the docs from spec.md.
- The first run failed two tests: the first HTTP call in a cold JVM exceeded the 150 ms timeout, and the closed-port test returned `TIMEOUT`.
  - Run on its own, the closed-port call gives a `ConnectException`, which maps to `ERROR` as the spec asks.
  - I added a `@BeforeAll` JVM warm-up with long timeouts, and the suite has passed every run since.
- Known limitation: Spring's `JdkClientHttpRequestFactory` read timeout starts its timer when the request is sent, so it also covers the connect phase. If a connection is still being set up after 150 ms (100 ms connect timeout plus scheduling delay), the outcome can be `TIMEOUT` instead of `ERROR`. Both count as breaker failures.
- Opened draft PR #33.
