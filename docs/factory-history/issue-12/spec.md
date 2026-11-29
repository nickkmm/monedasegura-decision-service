# Scoring-service client with timeout and circuit breaker

> Issue #12: Add the scoring-service client with timeout and circuit breaker

## Summary
- Intake accepted the issue as written (medium risk, security surface). The client sends a service secret, adds a pinned dependency and has time-sensitive breaker behaviour.
- The work is a new `scoring` package. `ScoringClient.score(transactionId, features)` calls `POST /score` through Spring `RestClient` on the JDK `HttpClient`, with a 150 ms response timeout, a 100 ms connect timeout and a core Resilience4j circuit breaker configured in code.
- The client never throws. It returns `ScoreOutcome`, which is either `Scored` or `Unavailable(TIMEOUT | CIRCUIT_OPEN | NO_MODEL | ERROR)`. A `ScoringStatus` bean exposes the breaker state and the time of its last change.
- Tests run against an in-test JDK `HttpServer` stub with no Spring context and no Testcontainers. The client is not wired into `POST /transactions` yet.

## Context
- **Shared spec.** It lives at `C:/Users/nicol/OneDrive/Documentos/icesi/securemoney/monedasegura-infra/docs/`. If anything disagrees, the docs win.
  - `api/scoring-api.yaml`, `POST /score`:
    - The request is `ScoreRequest` `{transactionId (uuid), features: Features}`. `Features` has `additionalProperties: false` and exactly the 19 snake_case names.
    - The response is `ScoreResponse` `{transactionId, score (0..1), modelVersion, latencyMs}`.
    - `400` and `401` are problem+json. `503` means "No model loaded; the decision-service must decide with rules only (degraded)".
    - Auth is the `serviceToken` scheme: header `X-Service-Token`, value from `SCORING_SERVICE_TOKEN`.
  - `architecture.md` step 4: the call goes through a circuit breaker with a timeout. If scoring does not answer, the decision uses rules only and is marked `degraded`.
  - `../monedasegura-infra/docker-compose.yml` (lines ~126-127) already passes `SCORING_SERVICE_URL=http://scoring-service:8000` and `SCORING_SERVICE_TOKEN` to this service, so no infra change is needed.
- **Worktree today.**
  - `src/main/java/com/monedasegura/decision/feature/FeatureVector.java` holds exactly the 19 catalog features in catalog order. Its `@JsonValue asMap()` serializes it as the flat `Features` object. `FeatureVector.of(Map)` rejects any other key set, so `scenario` and `source` cannot get in. `FeatureCatalog.vectorNames()` lists the 19 names.
  - There is no `scoring` package yet.
  - Configuration properties follow the pattern in `security/JwtProperties.java`: a `@ConfigurationProperties` record, registered with `@EnableConfigurationProperties` in a `@Configuration` class (`security/JwtConfiguration.java`). The app class has no `@ConfigurationPropertiesScan`.
  - `src/main/resources/application.yml` holds the env-backed settings, for example `security.jwt.secret: ${JWT_SECRET:}`. Test-only values go in `src/test/resources/config/application.yml`.
  - `pom.xml` uses the Boot 4.1.2 parent and has no Resilience4j. `spring-boot-starter-webmvc` brings `spring-web`, which contains `RestClient` and `JdkClientHttpRequestFactory`. Jackson 3 (`tools.jackson`) is on the classpath.
  - Tests live in `src/test/java/com/monedasegura/decision/...`. `DecisionServiceApplicationTests` boots the full context with Testcontainers Postgres, so any new bean must start with the default (empty) token and no scoring-service running.
  - `README.md` documents the env variables (`JWT_SECRET`, `DEMO_USERS_PASSWORD`).

## Requirements
1. **Dependency.** Add `io.github.resilience4j:resilience4j-circuitbreaker`, pinned through a `resilience4j.version` property in `pom.xml` to an explicit released version that resolves from Maven Central. Do not add the Resilience4j Spring Boot starter.
2. **Properties.** Add `scoring.ScoringProperties`, a `@ConfigurationProperties("scoring")` record bound in `application.yml` with these defaults:
   - `scoring.base-url: ${SCORING_SERVICE_URL:http://localhost:8000}`
   - `scoring.token: ${SCORING_SERVICE_TOKEN:}` (the only default is empty)
   - `scoring.score-timeout: 150ms`
   - `scoring.connect-timeout: 100ms`
   - `scoring.breaker.sliding-window-size: 20` (count-based)
   - `scoring.breaker.minimum-number-of-calls: 10`
   - `scoring.breaker.failure-rate-threshold: 50`
   - `scoring.breaker.slow-call-duration-threshold: 120ms`
   - `scoring.breaker.slow-call-rate-threshold: 50`
   - `scoring.breaker.wait-duration-in-open-state: 10s`
   - `scoring.breaker.permitted-number-of-calls-in-half-open-state: 3`

   Every value can be overridden. The app must still start when the token is empty.
3. **HTTP client.** `ScoringClient` builds its own `RestClient` with `RestClient.builder()`, on a `JdkClientHttpRequestFactory` over a JDK `HttpClient`. The `HttpClient` uses `connectTimeout(connect-timeout)` and the factory's read timeout is `score-timeout`. The base URL is `base-url`. Every call sends `X-Service-Token: <token>` and `Content-Type: application/json`. Do not add a TimeLimiter or an extra thread pool: the HTTP client timeout is the timeout.
4. **Request body.** The body is exactly `{"transactionId": "<uuid>", "features": {<the 19 names from FeatureVector>}}`, using a request record in the `scoring` package that holds the `FeatureVector`.
5. **API.** `ScoringClient.score(UUID transactionId, FeatureVector features)` returns `ScoreOutcome`, a sealed interface with these records:
   - `Scored(double score, String modelVersion, long latencyMs)`, where `latencyMs` is the `latencyMs` from `ScoreResponse`.
   - `Unavailable(Reason reason)`, with the enum `Reason { TIMEOUT, CIRCUIT_OPEN, NO_MODEL, ERROR }`.

   The method never throws to its caller, including on unexpected runtime exceptions.
6. **Outcome mapping and breaker accounting.**
   - 200 → `Scored`. It counts as a success, but it still counts as a slow call when it takes longer than the slow-call threshold.
   - 503 → `Unavailable(NO_MODEL)`. It counts as a failure.
   - Any other 5xx → `Unavailable(ERROR)`. It counts as a failure.
   - Response (read) timeout → `Unavailable(TIMEOUT)`. It counts as a failure.
   - Connection refused, connect timeout or any other I/O error → `Unavailable(ERROR)`. It counts as a failure. Note that `HttpConnectTimeoutException` is a subclass of `HttpTimeoutException`, so check for it first.
   - A 200 with a body that cannot be parsed → `Unavailable(ERROR)`. It counts as a failure.
   - 400, 401 or any other 4xx → logged at ERROR level with the status and the transaction id, and returned as `Unavailable(ERROR)`. It does **not** count as a breaker failure.
   - Breaker open (call not permitted) → `Unavailable(CIRCUIT_OPEN)`, without making any HTTP request.
7. **Breaker.** Build one `CircuitBreaker` (core Resilience4j, `CircuitBreakerConfig` built in code from `ScoringProperties.breaker`, `SlidingWindowType.COUNT_BASED`) per `ScoringClient`. `ScoringClient` must also have a plain constructor that takes `ScoringProperties`, so tests can create it without a Spring context.
8. **Status bean.** `scoring.ScoringStatus` exposes `state()` (the breaker state, `CLOSED | OPEN | HALF_OPEN` or Resilience4j's `CircuitBreaker.State`) and `lastStateChangeAt()` (an `Instant`). The time is updated from the breaker's state-transition event and is initialized to the time the breaker is created.
9. **Wiring.** Add `scoring.ScoringConfiguration` (`@Configuration` plus `@EnableConfigurationProperties(ScoringProperties.class)`). It exposes `ScoringClient` and `ScoringStatus` as beans that share the same breaker.
10. **Secrets.** The token value is never logged, put in an exception message or included in `toString()`. If `ScoringProperties` is a record, override its `toString()` to mask the token. No non-empty token default is committed in `src/main`.
11. **Tests.** Add `src/test/java/com/monedasegura/decision/scoring/ScoringClientTests.java`:
    - Use a JDK `com.sun.net.httpserver.HttpServer` stub on an ephemeral port. Each test can make it answer 200 with a `ScoreResponse`, 503, 400, after a 1 s sleep, or not at all. The stub records the number of requests and the last request's headers and body.
    - Build a `FeatureVector` with all 19 names.
    - Use short breaker timings in the tests, for example a few hundred ms open.
    - Do not use a Spring context or Testcontainers.
12. **Docs.**
    - `README.md`: document `SCORING_SERVICE_URL` (default `http://localhost:8000`) and `SCORING_SERVICE_TOKEN` (empty default, only from the environment, sent as `X-Service-Token`).
    - `AGENTS.md`, under "This repo": add a short "Scoring" bullet. It should say: call `scoring.ScoringClient.score`, which never throws and returns `ScoreOutcome`, and treat `Unavailable` as rules-only/`degraded`; tests stub the scoring-service with a JDK `HttpServer`.

## Acceptance criteria
1. A 200 from the stub (`{"transactionId": ..., "score": 0.93, "modelVersion": "v3", "latencyMs": 4}`) makes `score(...)` return `Scored(0.93, "v3", 4)`. The recorded request:
   - carries `X-Service-Token` equal to the configured test token;
   - is a `POST` to `/score`;
   - has a JSON body whose top-level keys are exactly `transactionId` and `features`, and whose `features` keys are exactly `FeatureCatalog.vectorNames()` (19 keys, no `scenario` or `source`).

   Verify with `ScoringClientTests`.
2. A stub that sleeps 1 s before answering makes `score(...)` return `Unavailable(TIMEOUT)` in under 300 ms of wall-clock time. The test asserts the elapsed time and may warm up the client with one call first. Verify with `ScoringClientTests`.
3. A 503 returns `Unavailable(NO_MODEL)`. A 500 returns `Unavailable(ERROR)`. A base URL pointing at a closed port returns `Unavailable(ERROR)`. None of these throws. Verify with `ScoringClientTests`.
4. A 400 returns `Unavailable(ERROR)` and does not count as a failure: after 10 calls that all get a 400, the breaker is still `CLOSED`. The output captured during the 400 call (Spring Boot `OutputCaptureExtension`) contains the status but not the configured token. Verify with `ScoringClientTests`.
5. After 10 failing calls (503 or 500), `ScoringStatus.state()` is `OPEN` and `lastStateChangeAt()` has moved forward. The next call returns `Unavailable(CIRCUIT_OPEN)` and the stub's request count is unchanged. Verify with `ScoringClientTests`.
6. Once the configured (short) open duration has passed, with the stub switched to 200, the permitted half-open calls all return `Scored` and the breaker returns to `CLOSED`. Verify with `ScoringClientTests`.
7. `src/main/resources/application.yml` contains `token: ${SCORING_SERVICE_TOKEN:}` under `scoring`, plus the other defaults from Requirement 2. `grep -rn "SCORING_SERVICE_TOKEN" src/main` shows no non-empty default.
8. `pom.xml` declares `resilience4j-circuitbreaker` with its version taken from a `resilience4j.version` property and no Resilience4j starter. `DecisionServiceApplicationTests` still starts the context with no scoring-service running.
9. `README.md` documents `SCORING_SERVICE_URL` and `SCORING_SERVICE_TOKEN`, and `AGENTS.md` has the Scoring bullet from Requirement 12.

## Out of scope
- Calls to `/retrain`, `/active-model`, `/models/{version}` and `/health` (these belong to the model-registry task).
- Retries, fallbacks to cached scores, bulkheads, and a TimeLimiter with its own executor.
- Using the client in `POST /transactions` or the decision logic, setting `degraded`, or writing anything to the database.
- Exposing `ScoringStatus` through a dashboard endpoint, an actuator health indicator or metrics.
- The Resilience4j Spring Boot starter, annotations (`@CircuitBreaker`) or AOP.
- Any change to `../monedasegura-infra` or to `factory/checks.sh` and `factory/config.json`.
- Failing startup or validating anything when the token is empty.

## Assumptions
- **Timeout mechanism.** The timeout is the JDK `HttpClient` request timeout, not a Resilience4j TimeLimiter. The issue allows either, and this avoids an extra thread pool on the critical path.
- **401 and other 4xx.** A 401 (and any other 4xx) is treated like the 400: it is logged and returned as `ERROR`, and it does not trip the breaker. Intake chose this reading, and a misconfigured token is not an outage of the scoring-service.
- **Connection errors.** Connection errors (refused, connect timeout) map to `ERROR`, not `TIMEOUT`. `TIMEOUT` means the service accepted the request and did not answer within `score-timeout`. This matches intake's scope.
- **Unparseable 200.** A malformed 200 body maps to `ERROR` and counts as a failure, because it is a server-side fault like a 5xx.
- **`Scored.latencyMs`.** This is the scoring-service's own `latencyMs` from `ScoreResponse`, not the client round-trip time. The issue's `Scored` fields mirror `ScoreResponse`.
- **Breaker property names.** The property names under `scoring.breaker.*` follow Resilience4j's config names in kebab-case. The issue gives the values but not the keys.
- **Half-open probes.** "A successful half-open probe closes it" is checked with the configured number of half-open calls (all succeeding). Resilience4j only decides after all permitted half-open calls have run.
- **Building the `RestClient`.** `ScoringClient` builds its own `RestClient` with `RestClient.builder()` instead of injecting Boot's `RestClient.Builder`. Boot 4's RestClient auto-configuration lives in a separate starter that this repo does not include, and the tests need no Spring context.
