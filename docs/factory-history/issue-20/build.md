STATUS: READY

# Build: Redis online feature store with Postgres fallback and rebuild

## Summary
- Committed transactions and session events now go to Redis after commit (`cust:{id}:tx`, `:last`, `:auth`). A failed write deletes `features:ready`.
- `RoutingRecentActivitySource` (`@Primary`) serves the 9 recent features from Redis when it can match Postgres exactly. In every other case, and on any Redis error, it falls back to Postgres.
- An async rebuild refills Redis, guarded by an in-JVM flag plus `SET features:rebuilding NX EX 300`. It is triggered by a missing marker or a Redis error, and at startup.
- `features.recent-source=redis|postgres` switches reads (default `redis`, tests `postgres`). The health check stays `UP` without Redis. `OnlineStoreStatus` reports `AVAILABLE`, `REBUILDING` or `UNAVAILABLE`.
- Round 1: everything new. `./mvnw -B verify` passes, 273 tests. Draft PR #44.

## Changes
- `pom.xml`: adds `spring-boot-starter-data-redis` and `spring-boot-starter-data-redis-test`.
- `src/main/resources/application.yml`:
  - `spring.data.redis.timeout: 50ms` and `connect-timeout: 100ms`. No host literal; host and port come from `SPRING_DATA_REDIS_HOST/PORT`.
  - `management.health.redis.enabled: false`.
  - `features.recent-source: redis`.
- `src/test/resources/config/application.yml`: `features.recent-source: postgres`.
- `TestcontainersConfiguration`: adds a `redis:7.4.1-alpine` `GenericContainer` bean with `@ServiceConnection(name = "redis")`.
- `feature/RecentActivityMath` (new, package-private): `DEFAULT_MINUTES_SINCE_PREV`, `MAX_SPEED_KMH`, `impliedSpeedKmh` and `normalizedCounterparty`, moved out of `PostgresRecentActivitySource`. That class otherwise behaves exactly as before.
- `feature/FeatureStoreKeys`: the key names and member formats.
  - Score is `epochMicros / 1000.0`.
  - Tx member is `{txId}:{amount}:{cp}`. `amount` is the `numeric(14,2)` value with trailing zeros stripped; `cp` is the first 12 hex characters of SHA-256, or `-` when the counterparty is empty and for `BALANCE_QUERY`.
  - Session member is `{eventId}:{eventType}`.
- `feature/FeatureStoreScripts`: the Lua scripts.
  - `APPEND_FACT`: ZADD, ZREMRANGEBYSCORE below the fact's `occurredAt - 24h`, EXPIRE 86400.
  - `UPDATE_LAST`: an atomic HSET that only applies when the key is absent or the new `at` is strictly newer.
  - `APPEND_TRANSACTION`: both of the above.
  - `READ`: everything one request needs. GET marker, tx members in `[at-24h, at)` with scores, ZCOUNT of tx at or after `at`, HGETALL last, auth members in the same range, ZCOUNT of auth at or after `at`, and EXISTS on the tx key.
- `feature/FeatureStore`: every Redis call goes through `execute`, which records the outcome in `OnlineStoreStatus` and first runs any pending marker deletion. `writeFailed()` bumps the failure counter, sets the "marker must be deleted" flag and tries the DEL. The flag is cleared on the next successful contact.
- `feature/FeatureStoreWriter`: `AFTER_COMMIT` listeners for `TransactionCommittedEvent` and `SessionEventCommittedEvent`. They always write, whatever the switch says. Errors are logged, passed to `writeFailed()`, and never propagated.
- `feature/RedisRecentActivitySource`: `lookup(input)` returns `Served(RecentActivity)` or `Declined(MARKER_ABSENT | OUT_OF_ORDER | STALE | EXPIRED)`, which are guards (a) to (d). A Redis error or timeout is thrown. Values are computed with the Postgres semantics (BigDecimal spend, `compareTo` on amount, the `-` cp never matching, the same defaults). `recentActivity()` throws when Redis declines.
- `feature/RoutingRecentActivitySource`: `@Primary`, the bean `FeatureService` receives.
  - With `postgres`, it calls only Postgres.
  - With `redis`, it uses one Redis lookup. It falls back on any decline or exception, and triggers a rebuild only on `MARKER_ABSENT` or an exception.
- `feature/FeatureStoreRebuilder`:
  - `trigger()` does a compare-and-set on the per-JVM flag on the caller thread, then hands off to the `@Async` loader.
  - `rebuildIfEmpty()` runs `@Async` on `ApplicationReadyEvent` in `redis` mode; errors are only logged.
- `feature/FeatureStoreLoader`: the `@Async` rebuild.
  - Takes `SET features:rebuilding 1 NX EX 300`. If the key exists or Redis is unreachable, it gives up quietly.
  - Loads tx and session rows with `occurred_at >= now - 25h`, and the latest transaction of every customer (`DISTINCT ON`). It sends them as script calls in pipelines of 500, merging and never deleting keys.
  - Sets `features:ready 1` only if the write-failure counter did not change while it ran.
  - Always deletes `features:rebuilding` in a `finally`.
- `feature/OnlineStoreStatus`: `status()` returns `UNAVAILABLE` when the latest command failed with a connection or timeout error (`DataAccessResourceFailureException` or `QueryTimeoutException`). Otherwise it returns `REBUILDING` while this JVM rebuilds, else `AVAILABLE`.
- `feature/FeatureStoreProperties` and `FeatureStoreConfiguration`: bind `features.recent-source`.
- `AGENTS.md`: the feature-store bullet in "This repo".
- Tests (`src/test/java/com/monedasegura/decision/feature/`):
  - `FeatureStoreFixtures` (writes facts through the real endpoints)
  - `RedisFeatureParityTests`
  - `RedisFeatureStoreTests`
  - `RedisOutageTests`
  - `RecentSourceSwitchTests`
  - `FeatureStoreKeysTests`
  - `RedisGuardsTests`

### Choices and small deviations to flag
- **One round trip is a Lua script, not a Spring pipeline.** In Spring Data Redis, a Lettuce pipeline opens a dedicated connection; with no pool configured, that means a new TCP connection per request. A Lua script is one round trip on the shared connection and is also atomic, so the read is a consistent snapshot. The rebuild does use `executePipelined`, in batches.
- **The rebuild has no upper time bound.** It loads facts with `occurred_at >= now - 25h` instead of `[now - 25h, now]`, so a future-dated fact is not lost. This is strictly safer for parity and costs nothing.
- **Amount format.** The member amount is `setScale(2, HALF_UP)` before stripping zeros. Whole COP gives exactly the plain integer string, and live writes and rebuilds always produce the same member.

## Acceptance criteria
1. [x] `RedisFeatureParityTests` passes: `./mvnw -B verify -Dtest=RedisFeatureParityTests` gives `Tests run: 2, Failures: 0` (and passes again in the full run).
   - **History.** Written through `POST /transactions` and `POST /session-events`, all in the last 50 minutes:
     - a TRANSFER with no counterparty, a BALANCE_QUERY and a CREDIT with an empty counterparty;
     - a duplicate charge, `Shop A` and ` shop a `, plus a back-dated `SHOP A` written after the newest transaction;
     - two `LOGIN_FAILED` events, one `PASSWORD_CHANGED`, and a back-dated `LOGIN_FAILED`.
   - **Query instants.** Eight, all after the newest fact. Four sit exactly on, or 1 µs past, the 5 m and 1 h window boundaries. Each one asserts that `lookup` is `Served`, equals `PostgresRecentActivitySource`, and that the router returns the same values.
   - **Back-dated transaction.** After the history, `km_from_prev` equals Haversine Medellin→Cali and `minutes_since_prev` = 1 ms. So the back-dated Bogota transaction did not overwrite `last`.
   - **Decline.** A query before the newest fact gives `Declined(OUT_OF_ORDER)`, and the router returns the Postgres values.
2. [x] `RedisFeatureStoreTests.aPostedTransactionIsWrittenToRedisAndAReplayWritesNothing`:
   - `ZRANGE` contains `{txId}:125000:{sha256("acc-shop-77")[0..12]}`;
   - `TTL` is in `(0, 86400]`;
   - `last` holds the posted lat and lon;
   - the replay with the same key returns 200 and leaves `ZCARD` unchanged.
3. [x] `RedisFeatureStoreTests.afterFlushallTheRequestUsesPostgresAndARebuildRestoresTheKeys`:
   - after `FLUSHALL`, the POST response features equal the Postgres values (with the new tx excluded), including `tx_count_1h=1` and `failed_logins_1h=1`;
   - Awaitility then sees `features:ready = 1`, and the tx key holds the pre-flush transaction plus the new one;
   - `auth` has its event, `last.at` is the new transaction, and `features:rebuilding` is gone.
4. [x] `RedisOutageTests` (its own `redis:7.4.1-alpine` container, wired through a `@Primary DataRedisConnectionDetails`, then stopped):
   - `POST /transactions` returns 201 in under 500 ms (wall time measured in the test; the log showed `latencyMs: 75`), with features equal to Postgres (`same_amount_counterparty_10m = 1`);
   - `OnlineStoreStatus.status()` is `UNAVAILABLE`;
   - `GET /api/v1/actuator/health` returns 200 with `status: UP`.
5. [x] `RecentSourceSwitchTests`: in `postgres` mode, with a wrong `tx` set, a wrong `last` and the marker in Redis, the router's values equal Postgres (`tx_count_5m=1`, `spend_24h=20000`). `@MockitoSpyBean RedisRecentActivitySource` shows `lookup` and `recentActivity` were never called, and the `INFO commandstats` delta is 0 for `get`, `evalsha`, `eval`, `zrangebyscore`, `zcount`, `hgetall` and `exists`.
6. [x] `RedisFeatureStoreTests.twoTriggersAtOnceRunOneRebuild`: two threads call `trigger()` at once with no marker. The loader's rebuild counter goes up by exactly 1, `features:ready` is `1`, and `features:rebuilding` is absent. `anotherInstancesRebuildGuardSkipsTheRebuild` also shows that an existing `features:rebuilding` means no rebuild runs and the marker stays absent.
7. [x] `grep -n "recent-source" src/main/resources/application.yml src/test/resources/config/application.yml` prints `application.yml:66:  recent-source: redis` and `config/application.yml:19:  recent-source: postgres`. Main `application.yml` has `timeout: 50ms`, `connect-timeout: 100ms` and `management.health.redis.enabled: false`, and no Redis host literal (only a comment naming the env vars).
8. [x] `AGENTS.md` "This repo" has the **Feature store** bullet, which covers four points:
   - reads go through `RoutingRecentActivitySource`;
   - the `features.recent-source` switch;
   - tests default to `postgres`, and Redis tests set `redis` and write through endpoints or events;
   - out-of-writer inserts must delete `features:ready`.

Also covered by unit tests:
- `FeatureStoreKeysTests`: the member format, the hash, the `-` cases for null, blank and `BALANCE_QUERY`, the amount strings, and the score precision.
- `RedisGuardsTests`: one test for each of guards (a) to (d), including the pending-deletion flag, plus the in-order case.
- `RedisFeatureStoreTests.aFailedWriteDeletesTheMarker`: `writeFailed()` deletes the marker and clears the flag.

## Validation
- `./mvnw -B verify -Dtest='FeatureStoreKeysTests,RedisGuardsTests,RedisFeatureParityTests,RedisFeatureStoreTests,RedisOutageTests,RecentSourceSwitchTests'`: the first run had 1 failure, a test-data bug in `RedisOutageTests` (the earlier transaction was 10 min old, outside the 10 m window). After the fix, `RedisOutageTests` passes and the others passed.
- `bash <main checkout>/factory/checks.sh`, run from the worktree (`./mvnw -B verify`): BUILD SUCCESS, `Tests run: 273, Failures: 0, Errors: 0, Skipped: 0`.
- No formatter or linter is configured in the repo; new lines follow the surrounding style (tabs, 120 columns).

## Log
### Round 1
- Checked the branch (`factory/017-add-the-redis-online`), read the spec, `features.md` ("Redis keys", "Write order", "Rebuild"), the feature, decision and customer code, and the existing tests.
- Added the dependencies, config and test container, extracted the shared helpers, and built the writer, the Redis source, the router, the rebuilder and loader, and the status bean, with tests for every acceptance criterion.
- Fixed one test-data bug in `RedisOutageTests`. The full gate passes.
- Commits:
  - `02f50e4` Add Redis and its test container
  - `a921f0a` Share the recent-activity helpers between sources
  - `71cd095` Add the Redis online feature store with Postgres fallback and rebuild
  - `c38c4fb` Document the feature store in AGENTS.md
- Pushed, and opened draft PR https://github.com/nickkmm/monedasegura-decision-service/pull/44.
