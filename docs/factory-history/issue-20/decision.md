ESCALATE

## Summary
- Adds the Redis online store for the 9 recent-activity features. Writes happen after commit, reads go through a `@Primary` router that falls back to Postgres, and an async rebuild is guarded by `SET features:rebuilding NX EX 300`. `OnlineStoreStatus` and the `features.recent-source` switch are also added.
- Gate round 1: `GATE: PASS` at HEAD `c38c4fb` (273 tests). The code review is `VERDICT: PASS` with no findings. All 8 acceptance criteria are met.
- It adds a dependency (`spring-boot-starter-data-redis` and its test starter) and new Redis config, so a person has to look at it.
- In places it is deliberately stricter than `features.md`. `cust:{id}:last` only moves forward in time, scores keep microsecond precision, and there are freshness and order guards that send requests to Postgres. A person should confirm these against the feature catalog.

## Why
The work is complete, in scope and well tested, and the gate and review are clean. Two things stop me from recommending a merge now. The change adds a Maven dependency. It also departs on purpose from the feature catalog in `monedasegura-infra/docs/features.md`, and this project's rules say a person checks that before merging. The departures are defensible and go toward correctness, but the docs win when they disagree, so either the docs or the code needs your explicit sign-off.

## Acceptance criteria
1. Parity test with the scripted history, boundary instants, no overwrite by the back-dated transaction, and the out-of-order decline: met. `RedisFeatureParityTests` covers 8 query instants, 4 of them on or 1 µs past a window boundary. It passes in the full run (build.md, checks.log).
2. A POSTed DEBIT is written to Redis (member format, TTL, `last`, replay leaves `ZCARD` unchanged): met. `RedisFeatureStoreTests.aPostedTransactionIsWrittenToRedisAndAReplayWritesNothing`.
3. After `FLUSHALL`, features match Postgres and the rebuild restores `tx`, `auth`, `last` and the marker: met. `RedisFeatureStoreTests.afterFlushallTheRequestUsesPostgresAndARebuildRestoresTheKeys`, with Awaitility.
4. Redis stopped: 201 in under 500 ms, `UNAVAILABLE`, health `UP`: met. `RedisOutageTests` stops its own container, and the log showed `latencyMs: 75`. The health indicator is disabled in `application.yml`.
5. In `postgres` mode, Redis is never read: met. `RecentSourceSwitchTests` checks it both ways, with a spy bean and with `INFO commandstats` deltas.
6. Two `trigger()` calls at once run exactly one rebuild: met. `RedisFeatureStoreTests.twoTriggersAtOnceRunOneRebuild` checks a counter delta of 1, then the marker set and the guard absent.
7. Config grep: met, and I checked this myself. The grep prints `application.yml:66: recent-source: redis` and `config/application.yml:19: recent-source: postgres`. Main config has `timeout: 50ms`, `connect-timeout: 100ms` and `management.health.redis.enabled: false`, and no host literal.
8. AGENTS.md feature-store bullet: met. I read it in the diff.

## For the human
Recommendation: don't merge yet

The code itself looks sound. Please check two things before merging.

1. **The new dependency.** `pom.xml` adds `spring-boot-starter-data-redis` and `spring-boot-starter-data-redis-test` (test scope). Both are managed by the Boot BOM. The service now reads `SPRING_DATA_REDIS_HOST` and `SPRING_DATA_REDIS_PORT`, which the issue says compose already provides. Confirm that compose and the deploy environment set them for this service.
2. **Departures from `../monedasegura-infra/docs/features.md` ("Redis keys", "Write order").** Decide for each one whether to accept it and update the docs (per AGENTS.md, a PR to `monedasegura-infra` comes first), or ask for the code to follow the docs as written:
   - `cust:{id}:last`: the docs say "overwritten on every transaction". The code only overwrites it when the new `at` is strictly newer, so back-dated simulator events don't overwrite it. See `FeatureStoreScripts.UPDATE_LAST`.
   - Scores: the docs say "epoch ms". The code stores epoch ms with a microsecond fraction (`epochMicros / 1000.0`), and `last.at` is stored as epoch microseconds. See `FeatureStoreKeys`.
   - Trim cutoff: the code trims from the fact's own `occurredAt - 24h`, not from wall-clock now.
   - Guards (a) to (d) in `RedisRecentActivitySource`: `MARKER_ABSENT`, `OUT_OF_ORDER`, `STALE` and `EXPIRED`. Out-of-order, re-evaluated and more-than-1-hour-old requests are sent to Postgres; the simulator's 01:00 card-fraud burst is one example. The 1 h freshness window is a performance trade-off for you to confirm.
   - Accepted residual gap: an expired `cust:{id}:auth` key under a request back-dated by up to 1 h could miss a 24-hour-old session fact (spec Assumptions).
   - The rebuild loads facts from `now - 25h` with no upper bound, not "the last 24 h".

Also worth knowing: while Redis is down, every request calls `trigger()`. A per-JVM flag limits this to one async attempt at a time.

Files to look at:
- `pom.xml`
- `src/main/resources/application.yml`
- `src/main/java/com/monedasegura/decision/feature/FeatureStoreScripts.java`
- `src/main/java/com/monedasegura/decision/feature/FeatureStoreKeys.java`
- `src/main/java/com/monedasegura/decision/feature/RedisRecentActivitySource.java`
- `src/main/java/com/monedasegura/decision/feature/RoutingRecentActivitySource.java`
- `src/main/java/com/monedasegura/decision/feature/FeatureStoreLoader.java`
- `src/main/java/com/monedasegura/decision/feature/FeatureStore.java`
- `factory/jobs/017-add-the-redis-online/spec.md` (Assumptions)
