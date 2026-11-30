# Redis online feature store with Postgres fallback and rebuild

> Issue #20: Add the Redis online feature store with Postgres fallback and rebuild

## Summary
- Adds a Redis store for the 9 recent-activity features, as `features.md` describes. Writes happen after commit, a `features:ready` marker records whether the data is complete, and an async rebuild guarded by `SET NX` refills it.
- A new `RoutingRecentActivitySource` replaces the Postgres source as the bean `FeatureService` uses. It falls back to `PostgresRecentActivitySource` when the marker is missing, when Redis fails or times out (50 ms), or when Redis can't give the exact Postgres answer. Back-dated, stale and re-evaluated requests are in that last group.
- `features.recent-source=redis|postgres` (default `redis`) turns Redis reads off for the latency comparison. Tests default to `postgres`, so the existing fixtures that insert rows directly keep working. Only the new Redis tests turn Redis on.
- An `OnlineStoreStatus` bean reports `AVAILABLE`, `REBUILDING` or `UNAVAILABLE`. `/actuator/health` stays `UP` when Redis is down.
- The main risk is exact parity with Postgres. The spec pins the score precision, the time-order guards and the rebuild horizon so that Redis either matches Postgres or is skipped.

## Context
- **Feature seam.** `src/main/java/com/monedasegura/decision/feature/RecentActivitySource.java` is the interface, and `RecentActivity.java` is the record holding the 9 values. `PostgresRecentActivitySource.java` is the only implementation today, a `@Component`. It uses the windows `[occurredAt - w, occurredAt)` and honours `FeatureInput.excludeTransactionId` (used by re-evaluation). It has these private helpers:
  - `DEFAULT_MINUTES_SINCE_PREV = 10080`
  - `MAX_SPEED_KMH = 2000`
  - `impliedSpeedKmh`
  - `normalizedCounterparty` (trim plus `toLowerCase(Locale.ROOT)`)

  `same_amount_counterparty_10m` is 0 when the counterparty is empty or the input is a `BALANCE_QUERY`. `spend_24h` excludes `BALANCE_QUERY`, while the tx counts include every type. `FeatureService.java` injects a single `RecentActivitySource`. `Haversine.java` computes distances, and `FeatureSql.java` holds the SQL helpers.
- **Events.** `decision/DecisionWriter.java` publishes `decision.TransactionCommittedEvent` (transactionId, customerId, type, amount, counterparty, latitude, longitude, occurredAt) inside the write transaction. `customer/SessionEventWriter.java` does the same for `customer.SessionEventCommittedEvent` (sessionEventId, customerId, eventType, occurredAt). Both are meant for `@TransactionalEventListener(phase = AFTER_COMMIT)`.
  - An idempotent replay (`DecisionPipeline.submit` through `TransactionQueries.replay`) never calls `write`, so it publishes nothing.
  - Timestamps are stored truncated to microseconds (`DecisionPipeline.storedInstant`).
  - Amounts are whole COP, `@DecimalMin("0")`, held as a `BigDecimal` in a `numeric(14,2)` column.
- **Async and startup.** `DecisionServiceApplication` has `@EnableAsync`. `model/RetrainingBootstrap.java` is the pattern for "run once at startup off the startup thread": `@Async` plus `@EventListener(ApplicationReadyEvent.class)`, with failures only logged.
- **Config.** Main config is `src/main/resources/application.yml`; test overrides are in `src/test/resources/config/application.yml`. Neither has Redis settings, and `pom.xml` has no Redis dependency. Starters follow the Boot 4 modular pattern, with a `-test` companion where one exists (for example `spring-boot-starter-actuator-test`). The compose file in `../monedasegura-infra/docker-compose.yml` passes `SPRING_DATA_REDIS_HOST/PORT` and runs `redis:7.4.1-alpine` with no persistence.
- **Tests.** `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java` gives Postgres as a `@ServiceConnection` bean and Kafka as a static, JVM-wide container. Existing tests insert `transaction` and `session_event` rows straight through SQL (`CaseFixtures`, `RetrainingFixtures`, `BacktestTests`, `RuleLifecycleTests`, `SimulatorTests`, `FeatureServiceTests`), which bypasses Redis. The transaction endpoint tests are in `transaction/TransactionIngestionTests.java`, and `rbac.TestAuth` supplies tokens.
- **Spec docs** (main checkout `../monedasegura-infra/docs/`): `features.md` sections "Where each feature comes from", "Redis keys", "Write order" and "Rebuild when Redis is empty"; `architecture.md` decision steps 2 and 6, the contingency, and background flow D.

## Requirements

### Dependencies and configuration
1. Add `spring-boot-starter-data-redis` (Lettuce) to `pom.xml`, plus its Boot 4 test companion if one exists. Add a Redis Testcontainer (`redis:7.4.1-alpine`, a `GenericContainer` with `@ServiceConnection(name = "redis")`, or equivalent) to `TestcontainersConfiguration`, so every test context has a Redis.
2. `application.yml` settings:
   - Host and port come only from `SPRING_DATA_REDIS_HOST` / `SPRING_DATA_REDIS_PORT`, through Boot's standard binding.
   - `spring.data.redis.timeout: 50ms`.
   - A connect timeout of at most 100 ms, so a dead Redis never blocks a request for long.
   - `features.recent-source: redis` (allowed values `redis | postgres`).
   - The Redis health indicator is disabled (`management.health.redis.enabled: false`, or the Boot 4 equivalent), so `/actuator/health` and its readiness group stay `UP` while Redis is down.
3. The test `application.yml` sets `features.recent-source: postgres`, so existing tests that insert rows straight through SQL keep their current results. Tests that exercise Redis set `redis` themselves.

### Shared computation
4. Move the constants and helpers that both sources need (`DEFAULT_MINUTES_SINCE_PREV`, `MAX_SPEED_KMH`, `impliedSpeedKmh`, `normalizedCounterparty`) into one package-private place in `feature`. Both sources use them, so nothing is duplicated. `PostgresRecentActivitySource` keeps its behaviour and stays a bean, but it is no longer the bean that `FeatureService` receives.

### Key format (exactly the keys in features.md)
5. `cust:{id}:tx` is a sorted set.
   - Score: `occurredAt` in epoch milliseconds, keeping the microsecond fraction (`epochMicros / 1000.0`). Window bounds use the same conversion, so comparisons match Postgres's microsecond timestamps exactly.
   - Member: `{txId}:{amount}:{cp}`.
     - `amount` is the plain integer COP string (`BigDecimal` with trailing zeros stripped, `toPlainString()`), and `0` for `BALANCE_QUERY`.
     - `cp` is the first 12 lower-case hex characters of SHA-256 (UTF-8) of the normalized counterparty from requirement 4. It is `-` when the normalized counterparty is empty, and also for `BALANCE_QUERY` (see Assumptions).
6. `cust:{id}:last` is a hash with `lat`, `lon` and `at`. `at` is the transaction's `occurredAt` at microsecond precision (epoch microseconds, as a string).
7. `cust:{id}:auth` is a sorted set. The score is the same as in requirement 5, and the member is `{eventId}:{eventType}`.
8. The marker is `features:ready` = `1`, and the rebuild guard is `features:rebuilding`.

### Writing
9. A `@TransactionalEventListener(phase = AFTER_COMMIT)` on `TransactionCommittedEvent` sends one pipeline with these commands:
   - `ZADD cust:{id}:tx`;
   - `ZREMRANGEBYSCORE` of members older than the written fact's `occurredAt - 24h`;
   - `EXPIRE cust:{id}:tx 86400`;
   - a conditional update of `cust:{id}:last` that sets `lat`, `lon` and `at` only when the key is absent or the new `at` is strictly greater than the stored one. It must be atomic, for example a small Lua script.
10. A `@TransactionalEventListener(phase = AFTER_COMMIT)` on `SessionEventCommittedEvent` sends `ZADD cust:{id}:auth` plus the same trim and `EXPIRE 86400`.
11. Writes are on, and never read the marker, whatever `features.recent-source` says. That keeps Redis consistent when the switch is flipped back.
12. A write failure never fails or slows the request beyond the Redis timeouts, and never propagates out of the listener. On failure the writer handles it like this:
    - It tries `DEL features:ready`.
    - If that also fails, it sets an in-memory "marker must be deleted" flag. The next successful Redis contact, read or write, deletes the marker first and clears the flag.
    - While the flag is set, the reader treats the marker as absent.
    - Each failure also bumps an in-memory failure counter that the rebuilder checks (requirement 17).

### Reading
13. `RedisRecentActivitySource` implements `RecentActivitySource`.
    - **One round trip.** It reads everything for a request in a single pipeline: `GET features:ready`, the tx members in `[occurredAt - 24h, occurredAt)`, the count of tx members with score `>= occurredAt`, `HGETALL cust:{id}:last`, the auth members in `[occurredAt - 24h, occurredAt)`, the count of auth members with score `>= occurredAt`, and whether the tx key exists.
    - **Same answer as Postgres.** It computes the 9 values with exactly the same semantics as `PostgresRecentActivitySource`:
      - tx counts over 5 m and 1 h include every type;
      - `spend_24h` is the `BigDecimal` sum of the member amounts, converted to double;
      - `same_amount_counterparty_10m` counts members with an equal amount (`compareTo`) and equal `cp`, is 0 when the input's counterparty is empty or the input is `BALANCE_QUERY`, and never matches a `-` member;
      - `minutes_since_prev`, `km_from_prev` and `implied_speed_kmh` come from `last`, with the same defaults when it is absent;
      - `failed_logins_1h` counts `LOGIN_FAILED` and `password_changed_24h` checks `PASSWORD_CHANGED`.
    - **When Redis can't be exact.** It reports that it can't serve the request (for example by returning an empty `Optional`) when any of these hold:
      - (a) the marker is absent, or the flag from requirement 12 is set;
      - (b) the request is out of order: a tx or auth member has score `>= occurredAt`, or `last.at >= occurredAt`. This covers re-evaluation with `excludeTransactionId`, whose own member has score `= occurredAt`.
      - (c) the request is stale: `occurredAt` is before `now - 1h`;
      - (d) the tx key is absent but `last.at >= occurredAt - 24h`, which means the facts expired.
    - It throws or flags on any Redis error or timeout.
14. `RoutingRecentActivitySource` implements `RecentActivitySource` and is the bean `FeatureService` receives (mark it `@Primary`, or wire it explicitly).
    - With `features.recent-source=postgres` it calls only the Postgres source and sends no Redis command.
    - With `redis` it tries the Redis source and falls back to Postgres for this request in every case of requirement 13 and on any Redis exception or timeout.
    - It triggers a rebuild when the marker is absent or the flag is set, and when Redis errored. It does not trigger one for (b), (c) or (d), because the data there is not wrong.
    - After the first Redis failure in a request it makes no further Redis calls for that request.

### Rebuild
15. `FeatureStoreRebuilder.trigger()` returns immediately and runs the rebuild on an `@Async` thread, never on the request thread. At most one rebuild runs per JVM (an in-memory flag), and across instances it is guarded with `SET features:rebuilding 1 NX EX 300`. When the `SET` fails because the key exists, it does nothing. When it fails because Redis is unreachable, it gives up quietly and the next trigger retries.
16. A rebuild does this:
    - For every customer with a transaction or session event in `[now - 25h, now]`, it loads those rows into `cust:{id}:tx` and `cust:{id}:auth` with the same member format, then sets `EXPIRE 86400`. The extra hour covers guard (c).
    - For every customer with any transaction, it sets `cust:{id}:last` from their latest transaction, using the same conditional "only if newer" update.
    - It merges with `ZADD` and never deletes keys first, so concurrent live writes are kept.
    - It loads in batches, not one round trip per row.
    - It reads from Postgres through `JdbcClient`, as `PostgresRecentActivitySource` does.
17. At the end, the rebuild sets `features:ready 1` only if the write-failure counter from requirement 12 did not change while it ran. Otherwise it leaves the marker absent, so the next request triggers a new rebuild. It always deletes `features:rebuilding` in a `finally`. A rebuild failure is only logged.
18. At `ApplicationReadyEvent`, when `features.recent-source=redis`, an async check (following the `RetrainingBootstrap` pattern) triggers the rebuild if the marker is absent. A Redis error at startup is only logged and never stops the application.

### Status
19. `OnlineStoreStatus` is a bean exposing `status()` with an enum `AVAILABLE | REBUILDING | UNAVAILABLE`:
    - `UNAVAILABLE` when the most recent Redis command, from a read, write or rebuild, failed with a connection or timeout error;
    - otherwise `REBUILDING` while this JVM's rebuild is running;
    - otherwise `AVAILABLE`.

    A successful Redis command returns it from `UNAVAILABLE`. It is not exposed through any endpoint.

### Docs and tests
20. Update `AGENTS.md`, section "This repo (monedasegura-decision-service)", with one bullet on the feature store. It should say:
    - recent features go through `feature.RoutingRecentActivitySource`;
    - `features.recent-source` switches between Redis and Postgres;
    - tests default to `postgres`, and a test that needs Redis sets `redis` and writes facts through the real endpoints or events, not SQL;
    - code that inserts `transaction` or `session_event` rows outside `DecisionWriter` or `SessionEventWriter` must delete `features:ready`.
21. Add the tests listed in Acceptance criteria under `src/test/java/com/monedasegura/decision/feature/`, plus unit tests for the member format (the hash value and the `-` cases) and for each of guards (a) to (d).

## Acceptance criteria
1. `RedisFeatureParityTests` passes. It writes a scripted history with times relative to now, all within the last hour, through the real write path (the listeners, the endpoints or the published events). The history includes several transactions, a duplicate charge (same amount and counterparty), a `BALANCE_QUERY`, a transaction with an empty counterparty, `LOGIN_FAILED` and `PASSWORD_CHANGED` session events, and back-dated events (written after a newer one). Then, for at least 4 query timestamps after the history, it asserts that `RedisRecentActivitySource` returns 9 values equal to `PostgresRecentActivitySource`. At least one timestamp must fall within 1 ms of a window boundary, and at least one must show the back-dated transaction did not overwrite `cust:{id}:last`. It also asserts that Redis declines a query timestamp before the newest fact, and that the router then returns the Postgres values. Verify with `./mvnw -B verify -Dtest=RedisFeatureParityTests`.
2. A test POSTs `/transactions` (a DEBIT with a counterparty) through the real endpoint, then checks Redis:
   - `ZRANGE cust:{id}:tx 0 -1` contains `{txId}:{amount}:{first 12 hex of SHA-256 of the trimmed lower-cased counterparty}`;
   - `TTL cust:{id}:tx` is `> 0` and `<= 86400`;
   - `HGETALL cust:{id}:last` holds the posted `lat` and `lon`;
   - replaying the same request with the same `Idempotency-Key` leaves `ZCARD` unchanged.
3. A test runs `FLUSHALL` and then POSTs a transaction.
   - The response features match the Postgres values.
   - After waiting for the async rebuild (Awaitility or polling with a timeout), `features:ready` is `1` and the customer's `tx`, `auth` and `last` keys are back.
4. A test against a Redis container it owns and stops (not the shared one) checks that, with Redis stopped:
   - `POST /transactions` returns 201 in under 500 ms, with features equal to the Postgres values;
   - after that, `OnlineStoreStatus.status()` is `UNAVAILABLE`;
   - `GET /actuator/health` returns 200 with `status` `UP`.
5. A test with `features.recent-source=postgres` puts deliberately wrong keys and the marker into Redis, then computes features. It asserts two things: the values equal the Postgres values, and Redis served no read commands, either through `INFO commandstats` deltas for `get`, `zrangebyscore`, `zcount`, `hgetall`, `exists` and `zrange`, or through a `@MockitoSpyBean` showing `RedisRecentActivitySource` was never called.
6. A test calls `FeatureStoreRebuilder.trigger()` twice at once, with no marker. Exactly one rebuild runs (observable through a counter or log, or by `SET features:rebuilding` already existing for the second one). Afterwards `features:ready` is `1` and `features:rebuilding` is absent.
7. `grep -n "recent-source" src/main/resources/application.yml src/test/resources/config/application.yml` shows `redis` in main and `postgres` in test. `application.yml` has the 50 ms Redis timeout and the Redis health indicator disabled, and has no Redis host literal other than Boot's default binding.
8. `AGENTS.md` contains the feature-store bullet from requirement 20.

## Out of scope
- Storing feature values in Redis, Redis persistence, and Redis Cluster or Sentinel.
- The latency measurement on the VM. A person does it and documents it.
- Any feature not in `features.md`, and changing the Postgres feature semantics.
- Exposing `OnlineStoreStatus` through the dashboard API or any endpoint, including the `REDIS_UNAVAILABLE` alert itself.
- Using Redis as a cache for anything else: rules, idempotency, sessions.
- Changing the seed loader or other bulk loaders. Requirement 20 only documents their marker rule.
- Editing `../monedasegura-infra` (docs or compose), `factory/checks.sh` or `factory/config.json`.
- Rewriting existing tests to go through Redis.

## Assumptions
- **Score precision.** Scores are epoch ms with a microsecond fraction rather than whole ms. The docs say "epoch ms" without precision, and Postgres stores microseconds, so whole ms would break parity at window edges.
- **Trim cutoff.** The trim uses the written fact's `occurredAt - 24h`, not wall-clock `now - 24h`. Wall-clock trimming would drop facts that back-dated requests need. Guard (b) makes event-time trimming exact.
- **Guards (b) to (d) and the 25 h rebuild horizon.** Exact parity is the requirement, and falling back to Postgres is always correct, only slower. The cost is that out-of-order, re-evaluated and more-than-1-hour-old requests (such as the simulator's 01:00 card-fraud burst) use Postgres. The 1 h freshness window is a product and performance trade-off the approver may want to confirm.
- **Residual case.** One case stays uncovered: an expired `cust:{id}:auth` key under a request back-dated by up to 1 h could miss a 24-hour-old session fact. It is accepted, like the docs' "same instant" limitation, because covering it needs a key that `features.md` doesn't define.
- **`BALANCE_QUERY` members.** These use `cp = -`. That keeps parity when a DEBIT of amount 0 shares a counterparty with a balance query, since Postgres excludes `BALANCE_QUERY` from `same_amount_counterparty_10m`.
- **`last.at` format.** It is stored as epoch microseconds. The docs don't fix a format, and microseconds keep `minutes_since_prev` exact.
- **The `postgres` switch.** It stops reads and the startup rebuild but not writes. Redis stays consistent, so switching back to `redis` never serves stale data under a surviving marker.
- **Tests default to `postgres`.** Many existing fixtures insert rows through SQL, which Redis can't see. Turning Redis on everywhere would silently change their features.
- **Failure counter and the "delete marker" flag.** These are in memory (single instance in the MVP). Across instances, the NX guard still prevents concurrent rebuilds.
- **Triggering a rebuild on a Redis error,** as the issue says. The per-JVM flag plus NX keep it to one quiet attempt at a time while Redis is down.
