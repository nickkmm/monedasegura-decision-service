DECISION: ACCEPT
RISK: medium
SURFACES: none
RESCOPED: yes

## Summary
- Accepted the Postgres feature computation (`FeatureService` and the 19 features) and the in-code `FeatureCatalog`.
- Left out `GET /features` (acceptance criterion 5). It needs the JWT and permission security from #8, and #8 is still at intake, not merged.
- The definitions in the issue match `docs/features.md` and `docs/model.md` §2, so no contract or catalog change is needed.
- Rated medium risk: it adds several SQL queries over shared tables and the contract the scoring-service and the rules depend on. It writes nothing.

## Scope
Build, in the `feature` package:
- `FeatureCatalog`: the 19 features in the order of features.md "Catalog (v1)", each with name, type (`number` | `integer` | `boolean` | `string`), English description and default. It also holds the pseudo-feature `score` (number, "Model output between 0 and 1; usable in rules only"), which is not part of the vector. `category` carries the 15 allowed values listed in the issue. The definition type should match the `FeatureDefinition` schema of `decision-api.yaml` (`name`, `type`, `description`, `allowedValues`), so the later endpoint only has to expose it.
- `FeatureInput` and `FeatureVector`, exactly as the issue describes. `FeatureVector` is an ordered map of exactly the 19 names with Integer / Double / Boolean / String values, and it serializes as the scoring-api `Features` object and as `features_json`.
- A `RecentActivitySource` interface with a single `PostgresRecentActivitySource` implementation for the nine "recent facts" features. `FeatureService` receives the source as a bean, so the Redis task can swap it in one place.
- The profile/history features (`km_from_home`, `account_age_days`, `device_age_days`, `amount_vs_avg_30d`, `is_new_device`, `customers_on_device`) and the transaction-only features (`amount`, `category`, `hour_of_day`, `is_night`).
- Every exact definition in the issue's "Exact definitions" section:
  - windows are `[occurredAt − w, occurredAt)` and skip `excludeTransactionId`;
  - `BALANCE_QUERY` counts for the velocity features but not for the 30-day average;
  - counterparties are compared trimmed and lower-cased;
  - speed cap and the zero cases;
  - haversine distance with radius 6371.0 km;
  - `America/Bogota` hour, with night = {22, 23, 0, 1, 2, 3};
  - day counts are fractional and never negative;
  - `customers_on_device` is at least 1;
  - a null `category` becomes `unknown`;
  - the defaults from features.md.
- Each group is computed with indexed SQL aggregates, never by loading a history into memory.
- Tests: acceptance criteria 1 to 4 as Testcontainers tests (`FeatureServiceTests`) on the shared test configuration from #7. Add a unit test that the catalog has 20 entries in order (19 plus `score`) and that `category` lists its allowed values.

Left out (a follow-up issue once #8 is merged): the `GET /features` controller, its `RULE_READ` check and the 403 test. Also out of scope, as the issue says: Redis, writing anything, scoring, rules, and any change to the feature catalog.

## Why
The local checkout is still the skeleton (only `DecisionServiceApplication`). Job 001 (#7, schema and Testcontainers) is merged, so the tables this task queries exist on `origin/develop`. Job 002 (#8, JWT and `@PreAuthorize` security) is still at intake. Without it, a `RULE_READ`-protected endpoint and its 403 test can't be built without duplicating #8's security setup. The rest of the issue is precisely specified, consistent with `features.md` and `decision-api.yaml` `FeatureDefinition`, and still fits in one PR once the endpoint is moved out.

## Questions
