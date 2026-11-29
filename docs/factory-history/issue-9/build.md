STATUS: READY

# Build: Compute the feature vector from Postgres

## Summary
- New `feature` package: `FeatureService.compute(FeatureInput)` returns the 19-feature `FeatureVector` of features.md, computed only from Postgres.
- `FeatureCatalog` holds the 19 features plus `score`, as `FeatureDefinition`s ready for the later `GET /features`.
- The nine recent-facts features sit behind `RecentActivitySource`, whose only implementation is `PostgresRecentActivitySource`; `ProfileFeatures` computes the customer and device features.
- Every value is an indexed SQL aggregate over `[occurredAt - w, occurredAt)` that skips `excludeTransactionId`. There is no migration and nothing is written.
- Draft PR #27; `./mvnw -B verify` passes, with 27 tests including 17 new ones.

## Changes
- `src/main/java/com/monedasegura/decision/feature/FeatureType.java`: `number|integer|boolean|string`, serialized in lower case through `@JsonValue`.
- `FeatureDefinition.java`: a record with `name`, `type`, `description`, `allowedValues` (`@JsonInclude(NON_NULL)`) and `defaultValue` (`@JsonIgnore`).
- `FeatureCatalog.java`: name constants, `vector()` (19 in catalog order), `all()` (20, ending with `score`) and `vectorNames()`. Defaults are Integer, Double or Boolean as the type requires, and `null` for `amount`, `hour_of_day`, `is_night` and `account_age_days`.
- `FeatureVector.java`: wraps an unmodifiable `LinkedHashMap` in catalog order, with `@JsonValue asMap()`. `of(...)` throws `IllegalArgumentException` unless the key set is exactly the 19 names.
- `FeatureInput.java`: the input record from Requirement 5.
- `RecentActivity.java` and `RecentActivitySource.java`: the nine recent values and the interface that returns them.
- `PostgresRecentActivitySource.java` (`@Component`, `JdbcClient`) runs three queries:
  - one aggregate over `transaction` on `customer_id` + `occurred_at` (24 h) with `COUNT ... FILTER` for 5 m, 1 h and same-amount/counterparty in 10 m, and `SUM` of non-`BALANCE_QUERY` amounts;
  - the previous transaction (`ORDER BY occurred_at DESC LIMIT 1`);
  - one aggregate over `session_event` (failed logins in 1 h, password changed in 24 h).

  It also computes the implied speed, capped at 2000.
- `ProfileFeatures.java` (`@Component`) runs:
  - the customer row by id, and throws `IllegalArgumentException` for an unknown customer;
  - the device row by id;
  - `AVG` over 30 d of non-`BALANCE_QUERY` amounts;
  - `EXISTS` on `transaction`/`session_event` by `customer_id` + `device_id`;
  - `COUNT(DISTINCT customer_id)` over the current customer UNION ALL the device's rows in 30 d.

  A null or missing device gets the defaults.
- `FeatureService.java` (`@Service`, `@Transactional(readOnly = true)`): it takes `RecentActivitySource` and `ProfileFeatures`, and computes `amount`, `category` (`unknown` when null or blank), `hour_of_day` (America/Bogota) and `is_night` itself.
- `Haversine.java`: the single haversine helper, with R = 6371.0 km.
- `FeatureSql.java`: shared helpers, namely the optional `AND id <> :excludeId` clause and Instant to UTC `OffsetDateTime`.
- `src/test/java/com/monedasegura/decision/feature/FeatureCatalogTests.java`: plain JUnit tests of catalog order, `score`, `allowedValues`, defaults, exact JSON of a vector and of the `tx_count_5m` definition, and rejection of bad key sets.
- `src/test/java/com/monedasegura/decision/feature/FeatureServiceTests.java`: Testcontainers tests for criteria 1 to 4, plus a missing device and an unknown customer.

## Acceptance criteria
1. [x] Scripted history: `computesEveryFeatureFromAScriptedHistory` asserts all 19 values with their Java types. The 3 transactions in 5 min give `tx_count_5m == 3`. A `" Shop "` transaction 4 min earlier against the input `"shop"` gives `same_amount_counterparty_10m == 1`. The `BALANCE_QUERY` gives `tx_count_1h == 4` and `amount_vs_avg_30d == 50000/80000`, the average of the non-BQ amounts only. Two `LOGIN_FAILED` events in 1 h give 2, and a third one 2 h earlier is not counted. `PASSWORD_CHANGED` 23 h earlier gives true, and a second customer on the device 5 d earlier gives `customers_on_device == 2`. `balanceQueryRaisesTheHourlyCountButNotTheAverage` also shows `tx_count_1h` going up by exactly 1 while the average stays the same. Both pass in `./mvnw -B verify`.
2. [x] No history: `aCustomerWithNoHistoryGetsTheDefaults` asserts every listed default, plus `category == "unknown"` for a null category. It passes.
3. [x] Impossible travel and night hours: `travelFromBogotaToMedellinInHalfAnHourIsImpossible` asserts km 240 ± 5 and speed 480 ± 10. `hourOfDayAndIsNightUseColombiaTime` checks four times: `04:30Z` gives 23 and night, `08:59Z` (03:59 local) gives night, `09:00Z` (04:00) gives not night, and `02:59Z` (21:59) gives not night. Both pass.
4. [x] Exclusions:
   - `anExcludedTransactionNeverCounts` and `anExcludedTransactionOfAnotherCustomerDoesNotCountOnTheDevice` show that the vector with `excludeTransactionId` equals the vector computed before the row existed. A control shows that the same row does change the counts, `same_amount`, `is_new_device` and `customers_on_device` when it is not excluded.
   - `rowsAtOrAfterTheTransactionNeverCount` inserts transactions and session events at `occurredAt` and `occurredAt + 1m`, for this customer and for another customer on the device, and the vector does not change.
   - All three pass.
5. [x] Catalog: `vectorHasTheNineteenFeaturesInCatalogOrder`, `fullCatalogEndsWithScore` and `onlyCategoryHasAllowedValues` pass.
6. [x] Serialization: `vectorSerializesToTheFlatFeaturesObject` compares against the exact JSON string. It has the 19 keys in catalog order, integers such as `3`, numbers such as `50000.0`, booleans and `"shopping_net"`, and it is built from a HashMap in a different order. `definitionSerializesOnlyTheContractFields` gives exactly `{"name":"tx_count_5m","type":"integer","description":"..."}`. Both pass.
7. [x] `grep -rn "PostgresRecentActivitySource" src/main/java` matches only `PostgresRecentActivitySource.java` (lines 17 and 25).
8. [x] `grep -rn "Repository\|List<\|Stream" src/main/java/com/monedasegura/decision/feature/` matches only the catalog's `List<String>`/`List<FeatureDefinition>`. No repository is used: all reads are aggregate SQL through `JdbcClient`. `git diff --stat origin/develop -- src/main/resources` is empty, so there is no new migration.

## Validation
- `cd <worktree> && bash <main checkout>/factory/checks.sh` (`./mvnw -B verify`): passed, 27 tests, 0 failures. The `duplicate key` WARN in the log comes from the existing `rejectsADuplicateTransactionIdempotencyKey` test.
- The greps for criteria 7 and 8 passed as described above.
- `git status --porcelain` printed nothing after the commits.

## Log
### Round 1
- I implemented spec.md. I chose `JdbcClient` native SQL over repository methods so that every feature is a single aggregate query on the existing indexes. `excludeTransactionId` is added as an SQL clause only when it is set, which avoids binding a typed null.
- Two commits: `c729a8c` for the production code and `b391a56` for the tests. I pushed `factory/003-compute-the-feature-vector` and opened draft PR #27 against `develop`.
- No UI, so I did not need the dev server or the browser.
