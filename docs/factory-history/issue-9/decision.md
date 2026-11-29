ESCALATE

## Summary
- Adds the `feature` package: `FeatureService.compute(FeatureInput)` builds the 19-feature vector of features.md from Postgres only, and `FeatureCatalog` holds the 19 features plus `score`.
- The nine recent-facts features sit behind `RecentActivitySource`. Its only implementation is `PostgresRecentActivitySource`, so the Redis task can swap it in one place.
- All spec criteria are met. Gate round 1 is PASS (27 tests, 17 new), and the code review is PASS with no findings.
- Intake moved `GET /features` (issue criterion 5) out because it needs #8's security, but the PR body still says `Closes #9`.
- There is no migration, env var, compose, dependency, security or contract change. This is escalated only because a person always merges in this project.

## Why
Every spec acceptance criterion has a matching test that passes in `./mvnw -B verify`. The final gate and the review both pass. The diff only adds files under `feature/` and its tests, which stays inside intake's Scope. None of the hard escalation triggers or this project's extra triggers apply. The catalog names, order, types, defaults and descriptions match `monedasegura-infra/docs/features.md` "Catalog (v1)".

## Acceptance criteria
1. Scripted history: met. `computesEveryFeatureFromAScriptedHistory` asserts all 19 values with their types: `tx_count_5m` 3, `same_amount_counterparty_10m` 1 (" Shop " vs "shop"), `tx_count_1h` 4 including the BALANCE_QUERY, `amount_vs_avg_30d` = 50000/80000, `failed_logins_1h` 2, `password_changed_24h` true, `customers_on_device` 2. `balanceQueryRaisesTheHourlyCountButNotTheAverage` checks that the count goes up by 1 while the average stays the same.
2. No history: met. `aCustomerWithNoHistoryGetsTheDefaults` asserts every default the spec lists, including `category` "unknown".
3. Impossible travel and night hours: met. I spot-checked the haversine by hand: Bogotá (4.7110, -74.0721) to Medellín (6.2442, -75.5812) is about 239 km, so 30 min gives about 477 km/h. Both are inside the test's 240 ± 5 and 480 ± 10. `hourOfDayAndIsNightUseColombiaTime` covers 23:30, 03:59, 04:00 and 21:59 Bogotá time.
4. Exclusions: met. `anExcludedTransactionNeverCounts` and `anExcludedTransactionOfAnotherCustomerDoesNotCountOnTheDevice` compare against a baseline, with a control showing the row would have counted. `rowsAtOrAfterTheTransactionNeverCount` covers rows at `occurredAt` and after it. I read the SQL: every query uses `occurred_at < :at` and the optional `id <> :excludeId`.
5. Catalog: met. `FeatureCatalogTests` checks the 19 names in order, 20 entries ending with `score` (number), and the 15 `allowedValues` on `category` only.
6. Serialization: met. The exact-JSON test covers the vector and the `tx_count_5m` definition (no `allowedValues`, no default).
7. One selection point: met. `FeatureService` takes `RecentActivitySource`, and `PostgresRecentActivitySource` is named only in its own file.
8. No history loading: met. All reads are aggregate `JdbcClient` SQL (`COUNT ... FILTER`, `SUM`, `AVG`, `EXISTS`, `COUNT(DISTINCT)`, `LIMIT 1`). No repositories are used and no migration is added.

## For the human
Recommendation: merge

Reasons:
- All spec criteria are met, the gate and the review pass, and the change stays in scope.
- It touches no JWT, permissions, scoring token, simulator rule, migration, env var or `docker-compose.yml`.
- It does not differ from `docs/features.md`, `model.md` or the contracts.

One thing to do before you merge:
- The PR body says `Closes #9`, but this PR leaves out issue #9's `GET /features` endpoint (`RULE_READ`, the 403 test), as agreed at intake because #8 isn't merged yet.
- If it merges as it is, #9 closes and the endpoint has no open issue.
- Either change the body to `Part of #9` or open the follow-up issue (`Depends on #8`) before merging.

Minor points, none of them blocking:
- Counterparties are normalized in Java with `String.trim()` and in SQL with `trim()`. Postgres `trim()` strips only spaces, while Java also strips tabs and control characters, so a stored counterparty with a tab would not match. This only matters for unusual data.
- An unknown customer throws `IllegalArgumentException`, as the spec says. The later `POST /transactions` task has to map that to a problem+json response.

Files to look at:
- `src/main/java/com/monedasegura/decision/feature/PostgresRecentActivitySource.java` (window SQL)
- `src/main/java/com/monedasegura/decision/feature/ProfileFeatures.java` (30-day average, new device, customers on device)
- `src/main/java/com/monedasegura/decision/feature/FeatureCatalog.java` (to compare with features.md)
- `src/test/java/com/monedasegura/decision/feature/FeatureServiceTests.java`
