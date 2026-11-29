DECISION: ACCEPT
RISK: high
SURFACES: none
RESCOPED: no

## Summary
- Accepted as written: a Redis online store for the 9 recent-activity features, with Postgres as the fallback and a rebuild.
- Both dependencies are merged: #16 (session events, PR #38) and #18 (Kafka publishing, PR #40). The shared docs already cover the Redis keys, write order and rebuild, so no contract change is needed first.
- Risk is high. The work involves after-commit writes, a distributed rebuild guard, fallback on timeout, and a strict parity requirement against the Postgres source.
- One point needs care: `cust:{id}:last` should only move forward in time. That is a stricter version of the docs, not a contradiction (see Scope).

## Scope
Build (all in the `feature` package plus config and tests):
- **Config.** Add the Spring Data Redis (Lettuce) dependency, with host and port from `SPRING_DATA_REDIS_HOST/PORT`. Set a 50 ms command timeout. Add `features.recent-source: redis | postgres`, default `redis`; `postgres` means Redis is never read. Add a Redis Testcontainer (`redis:7.4.1-alpine`) to the shared `TestcontainersConfiguration`. `/actuator/health` must stay `UP` while Redis is down.
- **Reading.** `RedisRecentActivitySource` computes the 9 recent features from `cust:{id}:tx`, `cust:{id}:last` and `cust:{id}:auth`, using only facts strictly before `occurredAt`. It must give the same results as `PostgresRecentActivitySource`. A `RoutingRecentActivitySource`, the bean `FeatureService` uses, does three things:
  - applies the config switch;
  - falls back to Postgres for the current request when `features:ready` is missing or Redis errors or times out;
  - in that case, also starts a rebuild.
- **Writing.** Writes happen after commit, from `TransactionCommittedEvent` and `SessionEventCommittedEvent`.
  - Members, the 24 h trim and the TTL follow `features.md`: `{txId}:{amount}:{cp}` with a 12-hex SHA-256 `cp`, `-` when the counterparty is empty, and amount 0 for `BALANCE_QUERY`; `{eventId}:{eventType}` for session events.
  - `cust:{id}:last` is updated only when the new `at` is newer than the stored one, so a back-dated event never overwrites a newer location. The docs say "overwritten on every transaction"; this is the safe reading for out-of-order simulator events. If a back-dated history means Redis can't reproduce the Postgres value of `last` for a given `occurredAt`, the reader must fall back to Postgres for that request rather than return a different value.
  - A replayed (idempotent) transaction writes nothing.
  - If a write fails, delete `features:ready`. If Redis can't be reached, remember that in memory and delete the marker the next time it can be reached.
- **Rebuild.** `FeatureStoreRebuilder` runs asynchronously, never on the request thread, guarded by `SET features:rebuilding 1 NX EX 300`. It reloads 24 h of `tx` and `auth` for active customers and `last` for every customer with a transaction, then sets `features:ready 1`. It also runs at startup when the marker is missing.
- **Status.** An `OnlineStoreStatus` bean reports `AVAILABLE`, `REBUILDING` or `UNAVAILABLE`.
- **Tests.** Acceptance criteria 1–5 from the issue. The stopped-Redis case must still return 201 in under 500 ms, report `UNAVAILABLE` and keep health `UP`.

Left out (as the issue says): storing feature values in Redis, Redis persistence, the latency measurement on the VM, any feature not in `features.md`, and exposing the status in the dashboard API (that comes later).

## Why
The current `feature` package already has the seam this needs: `RecentActivitySource`, used by `FeatureService`, with `PostgresRecentActivitySource` as the only implementation. `../monedasegura-infra/docs/features.md` defines the keys, the write order, the `features:ready` marker and the rebuild guard, so the work stays inside this repo. The work is large but tightly coupled. Writes are only safe because the rebuild and marker exist, and reads depend on both, so splitting it would leave a half-working store. It fits one focused PR.

## Questions
