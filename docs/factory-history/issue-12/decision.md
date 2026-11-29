ESCALATE

## Summary
- Adds the `scoring` package: `ScoringClient.score(UUID, FeatureVector)` calls `POST /score` through `RestClient` on the JDK `HttpClient` (150 ms response timeout, 100 ms connect timeout) behind a core Resilience4j circuit breaker. It never throws and returns `Scored` or `Unavailable(TIMEOUT | CIRCUIT_OPEN | NO_MODEL | ERROR)`.
- Round 1 gate passed: `GATE: PASS`, 63 tests green, and both the code and security reviews returned `VERDICT: PASS` with no findings.
- All 9 spec acceptance criteria are met. The change stays inside intake's Scope.
- A person needs to check it because it adds a dependency (`resilience4j-circuitbreaker` 2.4.0) and starts reading two environment variables (`SCORING_SERVICE_URL`, `SCORING_SERVICE_TOKEN`). The token is a service secret.

## Why
The work is complete and well tested. The client matches `scoring-api.yaml`, the token has only an empty default, and the request body can only carry the 19 catalog features. Under the factory rules, adding a dependency means escalating, and under this project's rules a new environment variable means a person checks the change before it merges.

## Acceptance criteria
1. 200 returns `Scored(0.93, "v3", 4)`; the request is a POST to `/score` with `X-Service-Token`, top-level keys `transactionId`/`features`, and exactly the 19 `FeatureCatalog.vectorNames()`: met. `okReturnsTheScoreAndSendsTheTokenAndTheFeatures` passes in checks.log.
2. A stub that sleeps 1 s gives `TIMEOUT` in under 300 ms: met. `slowAnswerTimesOutWithinTheScoreTimeout` asserts the elapsed time and passes.
3. 503 gives `NO_MODEL`, 500 gives `ERROR`, a closed port gives `ERROR`, and nothing throws: met. Those tests pass, and the log lines in checks.log show the mapping.
4. Ten 400s return `ERROR` and leave the breaker `CLOSED`, and the captured output has the status but not the token: met. `ScoringClient` calls `releasePermission()` on a 4xx and logs only the transaction id and status.
5. Ten failures open the breaker, `lastStateChangeAt` moves forward, and the next call is `CIRCUIT_OPEN` with the stub's request count unchanged: met. I spot-checked `failuresOpenTheBreakerAndThenNoRequestIsSent` (ScoringClientTests.java:176-194). It asserts `OPEN`, the timestamp moving forward, and the request count staying at 10 after the open-circuit call. `tryAcquirePermission()` returns before any HTTP call is made.
6. After the short open duration, the half-open calls succeed and the breaker is `CLOSED`: met. `successfulHalfOpenCallsCloseTheBreaker` passes.
7. `application.yml` has `token: ${SCORING_SERVICE_TOKEN:}` and the other defaults: met. I ran `grep -rn SCORING_SERVICE_TOKEN src/main`, which shows only the empty default and a Javadoc mention.
8. `pom.xml` pins `resilience4j-circuitbreaker` through `resilience4j.version` and adds no starter, and the context still starts: met. Confirmed in the diff, and `DecisionServiceApplicationTests` passes.
9. README documents both variables, and AGENTS.md has the Scoring bullet: met (commit 8349efd).

## For the human
Recommendation: don't merge yet. Merge once you have done the three checks below; nothing is wrong with the code itself.

1. **New dependency.** Approve `io.github.resilience4j:resilience4j-circuitbreaker` 2.4.0, pinned in `pom.xml` through the `resilience4j.version` property. It is the core library only: no Spring Boot starter and no AOP.
2. **Environment variables.** The app now reads `SCORING_SERVICE_URL` (default `http://localhost:8000`) and `SCORING_SERVICE_TOKEN` (empty default; sent as `X-Service-Token`). `../monedasegura-infra/docker-compose.yml` lines 126-127 already pass both, so no infra change is needed. Confirm that the empty-token behaviour is what you want: the app starts, every call gets a 401, which is logged at ERROR and does not trip the breaker, and decisions fall back to rules only. You get no warning at startup.
3. **AGENTS.md managed block.** The new "Scoring" bullet sits inside the `factory:end`-managed block. A reinstall from the `monedasegura-infra` factory template would drop it unless you also add it there.

Files to look at:
- `src/main/java/com/monedasegura/decision/scoring/ScoringClient.java`: outcome mapping, breaker accounting, and token handling (the token is a default header)
- `src/main/java/com/monedasegura/decision/scoring/ScoringProperties.java`: `toString()` masks the token
- `src/main/resources/application.yml`: the `scoring.*` block
- `pom.xml`
- `AGENTS.md`, `README.md`

Minor notes from the reviews, not blocking:
- `score` catches only `RuntimeException`, so a thrown `Error` would leave the breaker permit unreleased.
- A future task must not reuse this `RestClient` for other hosts, because the token is sent as a default header on every request it makes.
