# Compute the feature vector from Postgres

> Issue #9: Compute the feature vector from Postgres and serve the feature catalog

## Summary
- Adds a `feature` package. `FeatureService` computes the 19 features of `docs/features.md` for a transaction that is not stored yet, using only Postgres.
- Adds an in-code `FeatureCatalog` (19 features plus the pseudo-feature `score`). Its definitions have the shape of `FeatureDefinition`, so the later `GET /features` endpoint only has to expose them.
- The nine "recent facts" features go behind a `RecentActivitySource` interface. The only implementation is `PostgresRecentActivitySource`; the Redis task will add a second one.
- Following intake's rescope, `GET /features` and its `RULE_READ`/403 check are left out because they wait for #8 (security).
- Every value is computed with indexed SQL aggregates on the schema from #7. No migration and no writes.

## Context
- Shared spec (the docs win if they disagree with the code; never edit them from here), at `<main checkout>/../monedasegura-infra/docs/`:
  - `features.md`: the catalog, its order, types, defaults and definitions, the "Where each feature comes from" table and the Redis notes. The Redis notes are not built here, but they explain why `BALANCE_QUERY` adds amount 0 to the 24 h spend.
  - `model.md` §2: the tables `customer`, `device`, `session_event` and `transaction`, and their indexes.
  - `api/scoring-api.yaml` `components.schemas.Features`: the vector JSON. It has `additionalProperties: false` and all 19 names are required.
  - `api/decision-api.yaml` `components.schemas.FeatureDefinition`: `name`, `type` (enum `number|integer|boolean|string`), `description` and optional `allowedValues`.
- Code on the job branch (the skeleton plus #7):
  - Schema: `src/main/resources/db/migration/V1__schema.sql`. Indexes that already exist:
    - `transaction`: (`customer_id`, `occurred_at`), (`device_id`, `occurred_at`) and (`customer_id`, `device_id`);
    - `session_event`: the same three.

    `transaction.device_id` is nullable (seed rows), `counterparty` and `category` are nullable, `amount` is `numeric(14,2)`, and `customer.created_at` and `device.first_seen_at` are `NOT NULL`.
  - Entities and repositories:
    - `src/main/java/com/monedasegura/decision/transaction/` has `Transaction`, `TransactionRepository` and `TransactionType` (`DEBIT, CREDIT, TRANSFER, BALANCE_QUERY`);
    - `src/main/java/com/monedasegura/decision/customer/` has `Customer`, `Device`, `SessionEvent`, `SessionEventType` (`LOGIN_OK, LOGIN_FAILED, PASSWORD_CHANGED, DEVICE_REGISTERED`) and their repositories.
  - `src/main/resources/application.yml` runs JPA with `ddl-auto: validate` and Hibernate's JDBC time zone set to UTC.
  - Tests:
    - `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java` is the shared Postgres Testcontainer (`postgres:16.6-alpine`);
    - `PersistenceRepositoryTests.java` in the same folder shows the pattern: `@SpringBootTest`, `@Import(TestcontainersConfiguration.class)`, `@Transactional`, and entities built through the repositories.
- There is no `feature` package yet. Jackson 3 comes in through `spring-boot-starter-webmvc`.

## Requirements
1. All new production code lives in `com.monedasegura.decision.feature` (`src/main/java/com/monedasegura/decision/feature/`).
2. **`FeatureType`**: the values `number`, `integer`, `boolean` and `string`, serialized to JSON in lower case.
3. **`FeatureDefinition`**: name, type, an English description, `allowedValues` (a list, present only for `category`) and a default value. The default is `null` for the features whose features.md default is "—": `amount`, `hour_of_day`, `is_night` and `account_age_days`. Serialized with Jackson, a definition has exactly the contract fields: `name`, `type`, `description`, plus `allowedValues` only when it is non-null. The default is not part of the JSON.
4. **`FeatureCatalog`**:
   - It exposes the 19 vector features in the exact order of features.md "Catalog (v1)": `amount, amount_vs_avg_30d, spend_24h, tx_count_5m, tx_count_1h, same_amount_counterparty_10m, minutes_since_prev, km_from_home, km_from_prev, implied_speed_kmh, hour_of_day, is_night, category, is_new_device, device_age_days, customers_on_device, failed_logins_1h, password_changed_24h, account_age_days`.
   - Each one has the type and default from features.md. Integer defaults are Integers, number defaults are Doubles, and boolean defaults are Booleans.
   - Descriptions come from the features.md Definition column, in English.
   - It also exposes the full list (20 entries): the 19 in order, then `score` (`number`, "Model output between 0 and 1; usable in rules only").
   - `score` is never part of the vector.
   - `category` has these `allowedValues`, in this order: `entertainment, food_dining, gas_transport, grocery_net, grocery_pos, health_fitness, home, kids_pets, misc_net, misc_pos, personal_care, shopping_net, shopping_pos, travel, unknown`.
5. **`FeatureInput`**: a record with `customerId` (UUID), `deviceId` (UUID, nullable), `type` (`TransactionType`), `category` (String, nullable), `amount` (BigDecimal), `latitude` and `longitude` (double), `counterparty` (String, nullable), `occurredAt` (Instant) and `excludeTransactionId` (UUID, nullable).
6. **`FeatureVector`**:
   - It is an immutable, insertion-ordered `Map<String, Object>` with exactly the 19 names, in catalog order.
   - Value types are Integer for `integer` features, Double for `number`, Boolean for `boolean` and String for `string`.
   - Serializing it with the application's Jackson mapper gives a flat JSON object with exactly those 19 snake_case keys in catalog order. That is the scoring-api `Features` object and the content of `decision.features_json`.
   - The builder chooses the shape: a class or record wrapping a `LinkedHashMap` with `@JsonValue`, or an unmodifiable map type. It must reject construction unless the key set is exactly the 19 catalog names.
7. **`RecentActivitySource`**: an interface that, given a `FeatureInput`, returns the nine "recent facts" values: `tx_count_5m`, `tx_count_1h`, `same_amount_counterparty_10m`, `spend_24h`, `minutes_since_prev`, `km_from_prev`, `implied_speed_kmh`, `failed_logins_1h` and `password_changed_24h`. It returns them as a small record or as a partial map; the builder chooses. **`PostgresRecentActivitySource`** is its only implementation and is a Spring bean.
8. **`ProfileFeatures`**: a Spring bean that computes `km_from_home`, `account_age_days`, `device_age_days`, `amount_vs_avg_30d`, `is_new_device` and `customers_on_device` from Postgres.
9. **`FeatureService`**: a Spring bean with `FeatureVector compute(FeatureInput input)`.
   - Its constructor takes the `RecentActivitySource` bean and `ProfileFeatures`. This is the one place where the source is selected; it does not reference `PostgresRecentActivitySource` directly.
   - It computes the transaction-only features itself (`amount`, `category`, `hour_of_day`, `is_night`) and assembles the vector in catalog order.
   - It is read-only (`@Transactional(readOnly = true)` or no transaction) and writes nothing.
10. **Windows.** Every windowed value covers `[occurredAt − w, occurredAt)`: the lower bound is inclusive, the upper bound is exclusive. Transaction rows with `id = excludeTransactionId` never count, in any feature. Rows at or after `occurredAt` never count, in any feature.
11. **Exact definitions.**
    - `amount`: `input.amount` as a Double.
    - `category`: `input.category`, or `unknown` when it is null or blank. It is not validated against `allowedValues`.
    - `hour_of_day`: the hour (0 to 23) of `occurredAt` in `America/Bogota`.
    - `is_night`: true when `hour_of_day` is in {22, 23, 0, 1, 2, 3}.
    - `tx_count_5m` and `tx_count_1h`: the customer's transactions of any type, `BALANCE_QUERY` included, in the 5 min and 1 h windows.
    - `spend_24h`: the sum of the customer's non-`BALANCE_QUERY` amounts in the 24 h window; 0 when there are none.
    - `same_amount_counterparty_10m`: the customer's transactions in the 10 min window that meet all of these:
      - they are not `BALANCE_QUERY`;
      - their amount is numerically equal to `input.amount`;
      - their counterparty, trimmed and lower-cased, equals the input's trimmed, lower-cased counterparty;
      - their counterparty is not null or empty.

      The value is 0 when the input counterparty is null or blank, or when the input type is `BALANCE_QUERY`.
    - `minutes_since_prev` and `km_from_prev`: computed from the customer's latest transaction of any type strictly before `occurredAt` (no lower bound), skipping `excludeTransactionId`.
      - `minutes_since_prev` is the elapsed time in fractional minutes, and `km_from_prev` is the haversine distance from that transaction's coordinates to the input's.
      - With no previous transaction, they default to 10080.0 and 0.0.
    - `implied_speed_kmh`:
      - 0 when `km_from_prev` is 0;
      - 2000 when `minutes_since_prev` is 0 and km > 0;
      - otherwise `min(2000, km / (minutes / 60))`.
    - `failed_logins_1h`: the customer's `LOGIN_FAILED` session events in the 1 h window.
    - `password_changed_24h`: true when the customer has any `PASSWORD_CHANGED` session event in the 24 h window.
    - `km_from_home`: the haversine distance from `customer.home_latitude/home_longitude` to the input coordinates.
    - `account_age_days`: `max(0, occurredAt − customer.created_at)` in fractional days.
    - `device_age_days`: `max(0, occurredAt − device.first_seen_at)` in fractional days. It is 0.0 when `deviceId` is null or the device row does not exist.
    - `amount_vs_avg_30d`: `amount` divided by the average of the customer's non-`BALANCE_QUERY` amounts in the 30 d window. It is 1.0 when there is no such transaction or the average is 0.
    - `is_new_device`:
      - true when no transaction (excluding `excludeTransactionId`) and no session event of this customer with this device has `occurred_at < occurredAt`, at any time back;
      - true when `deviceId` is null.
    - `customers_on_device`: the number of distinct customers in the union of the current customer and the customers of `transaction` and `session_event` rows on this device in the 30 d window. The current customer always counts, so the minimum is 1. It is 1 when `deviceId` is null.
    - Haversine uses an Earth radius of 6371.0 km and is implemented once, in one helper.
12. **Queries.**
    - Each group is computed with a handful of SQL aggregate queries (`COUNT`, `SUM`, `AVG`, `COUNT(DISTINCT …)`, `EXISTS`, `ORDER BY occurred_at DESC LIMIT 1`). Either JPQL/`@Query` on the existing repositories or native SQL in the `feature` package (`JdbcClient`, `NamedParameterJdbcTemplate` or `EntityManager`) is fine.
    - Each query filters on `customer_id` or `device_id` plus `occurred_at`, so the existing indexes serve it.
    - No code loads lists of `Transaction` or `SessionEvent` entities to compute a feature.
    - No new migration is needed or added.
13. **A missing customer.** If `customerId` does not exist, `compute` throws an exception and returns no vector.
14. **Tests** (Testcontainers through `TestcontainersConfiguration`):
    - `src/test/java/com/monedasegura/decision/feature/FeatureServiceTests.java` covers acceptance criteria 1 to 4;
    - a plain JUnit `FeatureCatalogTests` covers the catalog and serialization checks below.
15. **Docs.** No change to `AGENTS.md` and none to the shared docs.

## Acceptance criteria
1. **Scripted history.** `FeatureServiceTests` builds one customer with a home, a device first seen N days earlier, transactions and session events. It calls `FeatureService.compute` and asserts all 19 values, each with the right Java type: Integer, Double, Boolean or String. In particular:
   - 3 transactions in the last 5 min give `tx_count_5m == 3`;
   - an earlier transaction 4 min before with the same amount and counterparty `" Shop "`, against an input counterparty of `"shop"`, gives `same_amount_counterparty_10m == 1`;
   - a `BALANCE_QUERY` in the last hour raises `tx_count_1h` by 1 and does not change `amount_vs_avg_30d` (asserted against the average of the non-`BALANCE_QUERY` amounts);
   - `LOGIN_FAILED` events in the last hour give `failed_logins_1h`, and a `PASSWORD_CHANGED` 23 h earlier gives `password_changed_24h == true`;
   - a second customer's session event on the same device within 30 days gives `customers_on_device == 2`.

   Verify with `./mvnw -B verify`, where the test passes.
2. **No history.** For a brand-new customer (created at `occurredAt`, no transactions or events, input device not seen before), `compute` returns exactly the features.md defaults:
   - `minutes_since_prev` 10080.0, `km_from_prev` 0.0 and `implied_speed_kmh` 0.0;
   - `amount_vs_avg_30d` 1.0 and `spend_24h` 0.0;
   - `tx_count_5m`, `tx_count_1h`, `same_amount_counterparty_10m` and `failed_logins_1h` all 0;
   - `password_changed_24h` false, `is_new_device` true and `customers_on_device` 1;
   - `account_age_days` 0.0;
   - `category` `unknown` when the input category is null.

   A test in `FeatureServiceTests` asserts this.
3. **Impossible travel and night hours.**
   - A previous transaction in Bogotá (4.7110, -74.0721) 30 min earlier and a current one in Medellín (6.2442, -75.5812) give `km_from_prev` within 240 ± 5 and `implied_speed_kmh` within 480 ± 10.
   - `is_night` is true for `occurredAt` at 23:30 and 03:59 `America/Bogota` and false at 04:00 and 21:59.
   - `hour_of_day` matches the Bogotá hour (for example `2026-11-28T04:30:00Z` gives 23).

   Tests in `FeatureServiceTests` assert all three.
4. **Exclusions.**
   - A stored transaction whose id is passed as `excludeTransactionId` changes none of the counts, sums, `minutes_since_prev`, `is_new_device` or `customers_on_device`, compared with the same input without that row.
   - Transactions and session events at or after `occurredAt` never count, in any feature.

   Tests in `FeatureServiceTests` assert both.
5. **Catalog.** `FeatureCatalogTests` asserts that:
   - the vector catalog has the 19 names in the exact order of Requirement 4;
   - the full catalog has 20 entries, ending with `score` of type `number`;
   - `category` has the 15 allowed values listed in Requirement 4, and no other entry has `allowedValues`.
6. **Serialization.** A test serializes a `FeatureVector` with Jackson and asserts a flat JSON object with exactly the 19 snake_case keys in catalog order: integers as JSON integers, numbers as JSON numbers, booleans and a string. It also serializes the `tx_count_5m` definition and asserts the fields `name`, `type` (`"integer"`) and `description`, with no `allowedValues` and no default field.
7. **One selection point.** `grep -rn "PostgresRecentActivitySource" src/main/java` matches only its own file: `FeatureService` depends on `RecentActivitySource`.
8. **No history loading.** No class under `src/main/java/com/monedasegura/decision/feature/` calls a repository method that returns a `List` or `Stream` of `Transaction` or `SessionEvent`, as a read of the package shows. No file is added under `src/main/resources/db/migration/`.

## Out of scope
- The `GET /features` controller, its `@PreAuthorize("hasAuthority('RULE_READ')")`, any security configuration and the 403 test. These come in a follow-up issue after #8.
- Redis: no Redis dependency, no `RedisRecentActivitySource`, no `features:ready` handling, no fallback switch.
- Writing anything: no persisting transactions or decisions, no `features_json` writes, no Redis updates.
- Scoring-service calls, the rule engine, the `POST /transactions` flow, the simulator and seed loading.
- Any change to the feature catalog or to the shared docs and contracts in `monedasegura-infra`.
- New migrations or indexes, and caching or per-customer profile tables.
- Configuration options, feature flags or alternative distance formulas.

## Assumptions
- **`BALANCE_QUERY` adds 0 to `spend_24h`.** features.md says `BALANCE_QUERY` counts only for velocity, and the Redis key stores its amount as `0`; Postgres and Redis must agree.
- **The current transaction is not counted in its own windows.** features.md says the transaction itself is excluded and is not stored yet, so 3 earlier transactions in 5 min give 3, as acceptance criterion 1 of the issue expects.
- **A `BALANCE_QUERY` input gets `same_amount_counterparty_10m` 0, and the other features are computed normally.** The issue says `BALANCE_QUERY` never matches, and balance queries are never scored.
- **A null `deviceId`, or a device with no row, gives the device defaults** (`is_new_device` true, `device_age_days` 0, `customers_on_device` 1). features.md says seed rows without a device take the defaults.
- **`minutes_since_prev` is not capped at 10080.** The issue and features.md define only the default, not a cap.
- **`excludeTransactionId` applies only to `transaction` rows.** It is a transaction id; session events are not transactions.
- **`category` values are not validated against `allowedValues`.** Validation belongs to the transaction API, and this task must not change the catalog.
- **An unknown `customerId` throws.** `account_age_days` has no default, and callers always pass an existing customer.
- **`occurredAt` is an `Instant` and `amount` a `BigDecimal` in `FeatureInput`.** They match the existing `Transaction` entity types.
- **The default value lives on `FeatureDefinition` but is excluded from JSON.** The issue asks the catalog to carry defaults, while the contract's `FeatureDefinition` has no default field.
- **The 100 ms budget is met through indexed aggregate queries, not a timing test.** Timing assertions are flaky in CI on Testcontainers.
