# Simulator runs and the masked customer picker

> Issue #22: Add the simulator and the customer picker

## Summary
- Adds `GET /customers` (a masked, searchable, paged picker) and `POST /simulator/runs`, which generates NORMAL, CARD_FRAUD, ATO or ORIGINATION traffic from a customer's real habits.
- Every generated event goes through the existing `DecisionPipeline.submit` and `SessionEventService.submit`, one call at a time with a fresh key. There is no second decision path.
- The randomness comes from an injectable `RandomGenerator` bean, so `SimulatorTests` can fix the seed and check issue criteria 1 to 5.
- Two of the issue's criteria can't be met as written with the current feature definitions (`is_new_device`, and `amount_vs_avg_30d` on later card-fraud charges). The spec adjusts the scenario and the check, and lists both under Assumptions for a human to confirm.

## Context
- **Contract** (`<main checkout>/../monedasegura-infra/docs/api/decision-api.yaml`):
  - `POST /simulator/runs` (lines ~571-596) returns 201 `SimulationResult` (400/401/403/404).
  - `GET /customers` (lines ~598-622) takes `q`, `page` and `size`, and returns `PageMeta` plus `items: Customer[]`.
  - The schemas are `Customer` (~903), `SessionEvent` (~1004), `SimulationRequest` and `SimulationResult` (~1202-1219). All of them need `SIMULATOR_RUN`.
  - Background is in `docs/data.md` §3 (simulator) and §4 (golden rule), and `docs/features.md`.
- **Decision path**: `src/main/java/com/monedasegura/decision/decision/DecisionPipeline.java`.
  - `submit(TransactionCommand, idempotencyKey)` returns a `Submission` whose `result()` is a `transaction.TransactionResult`. It throws `NotFoundException` for an unknown customer.
  - It resolves the device by fingerprint through `customer.DeviceRegistry`, computes features, scores, evaluates rules and writes through `DecisionWriter` (its own `@Transactional`).
  - `TransactionCommand` carries `source` and `scenario`. `transaction.TransactionController` builds it with `SIMULATOR`/`NORMAL` and uses `transaction.ScenarioAccess.canSee` to decide whether `scenario` is returned.
- **Session events**: `customer/SessionEventService.submit(SessionEventInput, idempotencyKey)` returns a `SessionEventSubmission` whose `event()` is a `SessionEventResponse` (the contract's `SessionEvent`).
  - For an unknown customer it throws `FieldValidationException` (400), not 404.
  - It registers unknown fingerprints through `DeviceRegistry`.
- **Customers**: `customer/Customer.java` is the entity.
  - `created_at` is set by `@CreationTimestamp`, so a value set before insert is overwritten. ORIGINATION needs `created_at = now − 15 min`.
  - `customer/CustomerRepository.java` is a bare `JpaRepository`.
  - `customer/CustomerMasker.mask(...)` returns the contract's `CustomerResponse`. It is the only allowed way to expose a customer.
  - There is no customer controller yet.
- **Devices**: `device.fingerprint` is globally unique (`V1__schema.sql`), so new fingerprints must be unique, for example `sim-` plus a random UUID.
- **Features** (`feature/ProfileFeatures.java`, `feature/PostgresRecentActivitySource.java`, `feature/FeatureService.java`):
  - Every window is `[occurredAt − w, occurredAt)`, read from Postgres.
  - `is_new_device` is false as soon as the device appears in an earlier transaction **or session event** of that customer.
  - `amount_vs_avg_30d` averages every earlier non-BALANCE_QUERY transaction in 30 days, including earlier simulated ones.
  - `is_night` is a Bogotá hour in {22, 23, 0, 1, 2, 3}.
  - `failed_logins_1h` and `password_changed_24h` count the customer's session events on any device.
- **Seeded rules** (`V2__seed_rbac_and_rules.sql`):
  - `ATO_FAILED_LOGINS` (`failed_logins_1h >= 3` AND `is_new_device = true`, BLOCK)
  - `HIGH_AMOUNT_NEW_DEVICE` (amount ≥ 3,000,000 on a new device, REVIEW)
  - `VELOCITY_1H` (`tx_count_1h > 5`, BLOCK)
  - `SCORE_BLOCK` (≥ 0.9) and `SCORE_REVIEW` (≥ 0.6)
  - ADMIN holds `SIMULATOR_RUN` and ANALYST does not.
- **Web conventions**: the `web` package has `PageParams`, `PageResponse`, `NotFoundException`, `FieldValidationException` and `ApiExceptionHandler`. The controller pattern to copy is `customer/SessionEventController.java` and `cases/CaseController.java`.
- **Test helpers**:
  - Auth: `rbac/TestAuth`.
  - Containers: `TestcontainersConfiguration`.
  - Scoring stub: JDK `HttpServer` stubs, see `transaction/TransactionIngestionTests` (its `StubScoringService`) and `scoring/ScoringStub`.
  - Seeding history rows: `JdbcClient`, as `TransactionIngestionTests` does.

## Requirements

### `GET /customers`
1. Add `GET /customers` in the `customer` package. It needs `@PreAuthorize("hasAuthority('SIMULATOR_RUN')")`, takes an optional `q` and a `@Valid PageParams`, and returns `PageResponse<CustomerResponse>`. Every item is built with `CustomerMasker.mask`.
2. Results are ordered by `home_city`, then `id`.
3. When `q` is non-blank (after trimming), keep a customer if either of these contains `q`, case-insensitively:
   - its `home_city`;
   - the first whitespace-separated word of `full_name`.

   Never match on `document_number` or the other words of the name. `q` is always a bound parameter, and SQL `LIKE` wildcards in it (`%`, `_`, `\`) are escaped so they match literally. A blank or missing `q` means no filter.
4. `total` is the count of matching customers. `page` and `size` echo the request.

### `POST /simulator/runs` (package `simulator`)
5. Add `SimulatorController` with `@PreAuthorize("hasAuthority('SIMULATOR_RUN')")` that returns 201 and a `SimulationResult` record (`scenario`, `customer`, `sessionEvents`, `results`) matching the contract.
6. Validate the request (`SimulationRequest`):
   - `scenario` is required and must be one of NORMAL, CARD_FRAUD, ATO or ORIGINATION. A missing or other value (including `DATASET_FRAUD`) gives 400.
   - `count` is 1 to 50 and defaults to 1. Outside that range gives 400.
   - `customerId` is required unless the scenario is ORIGINATION. If it's missing, throw a 400 `FieldValidationException` naming `customerId`. ORIGINATION ignores `customerId`.
   - An unknown `customerId` gives 404 (`NotFoundException`), and nothing is generated.
7. Submit every generated transaction through `DecisionPipeline.submit` with a `TransactionCommand` that has:
   - `source = SIMULATOR`, `scenario` = the requested scenario and `currency = "COP"`;
   - an explicit `occurredAt`;
   - `idempotencyKey = UUID.randomUUID().toString()`.

   Submit every session event through `SessionEventService.submit` with an explicit `occurredAt` and a fresh UUID key. Submit all events (session events and transactions together) in ascending `occurredAt` order, one at a time.
8. The run is **not** wrapped in one database transaction, so each event commits before the next is computed, exactly as separate API calls would.
9. Capture `now` once per run, at the start. No generated `occurredAt` is after `now`. All amounts are whole COP, rounded to the nearest 100.
10. Add a `@Configuration` in `simulator` that exposes a `java.util.random.RandomGenerator` bean, which is the only source of randomness for amounts, choices and offsets. Tests replace it with a seeded `@Primary` bean. Fresh UUIDs (idempotency keys, fingerprints) may use `UUID.randomUUID()`.
11. Add `CustomerHabits`, read from Postgres for the customer:
    - **Average amount**: the average of its non-BALANCE_QUERY transaction amounts in `[now − 90 d, now)`, or 150,000 if there are none.
    - **Top 3 categories**: by count over the same window, non-null only, or `["grocery_pos"]` if there are none.
    - **Top 3 counterparties**: by count, non-blank only, or a fixed fallback list in the simulator if there are none.
    - **Home coordinates**: from `customer`.
    - **Usual device**: the most used device fingerprint across its transactions and session events. If it has none, a new unique fingerprint is used, which the pipeline registers on first use.
12. "Near home" means a random point within 5 km of the home coordinates.
13. **NORMAL**: `count` DEBIT transactions.
    - They are 15 min apart and the last one is at `now`.
    - Amount = average × uniform(0.5, 1.5).
    - Category and counterparty are picked from the top lists, the location is near home and the device is the usual one.
14. **CARD_FRAUD**: n = max(count, 3) DEBIT transactions.
    - Category is `shopping_net` or `misc_net`, and the counterparty comes from a fixed list of online merchants in the simulator.
    - Amount = average × uniform(5, 10). The location is near home and the device is the usual one.
    - The first is at 01:00 America/Bogota and each next one is 1 to 3 min (uniform) after the previous one. Use the most recent 01:00 Bogotá for which the whole burst ends at or before `now`. If the burst would end after `now`, use the day before.
    - The second transaction repeats the first one's amount and counterparty exactly.
15. **ATO**:
    - **Session events**: 6 events at `now − 10 min` through `now − 5 min`, 1 min apart, in this order: 3 × `LOGIN_FAILED`, `LOGIN_OK`, `PASSWORD_CHANGED`, `DEVICE_REGISTERED`. They are all on one brand-new fingerprint.
    - **Transfers**: 2 TRANSFERs at `now − 1 min` and `now`, each on its **own** additional brand-new fingerprint, so both have `is_new_device = true`; see Assumption 1.
    - Each transfer is for max(2,000,000, average × 8). Its location is the exact coordinates of a city from the list in requirement 17 at least 300 km from home, chosen at random among the qualifying ones, or the farthest city if none qualifies.
    - Each transfer's counterparty comes from a fixed list of fictitious recipient names and its category is null.
16. **ORIGINATION**:
    - **Customer**: create one with a full name built from fixed lists of fictitious Colombian first names and surnames, a 10-digit document from a fixed list, `country = CO`, and as home a random city from the list in requirement 17 (name and coordinates). `created_at` is `now − 15 min`; insert it so the value is kept, for example with `JdbcClient`. Other customer inserts must keep defaulting to the current time.
    - **Session events**: on one new fingerprint, `DEVICE_REGISTERED` at `now − 14 min` and `LOGIN_OK` at `now − 13 min`.
    - **Transfers**: 3 TRANSFERs on that device at `now − 4 min`, `now − 2 min` and `now`, each for uniform(3,000,000, 9,000,000). They are located near home, with a counterparty from the recipient list and a null category.
17. The city list is a constant in `simulator`:

    | City | Latitude | Longitude |
    |---|---|---|
    | Bogotá | 4.7110 | −74.0721 |
    | Medellín | 6.2442 | −75.5812 |
    | Cali | 3.4516 | −76.5320 |
    | Barranquilla | 10.9685 | −74.7813 |
    | Cartagena | 10.3910 | −75.4794 |
    | Bucaramanga | 7.1193 | −73.1227 |
    | Pereira | 4.8133 | −75.6961 |
    | Cúcuta | 7.8939 | −72.5078 |

18. **Response**:
    - `scenario` echoes the request.
    - `customer` is `CustomerMasker.mask` of the customer the run used (the new one for ORIGINATION).
    - `sessionEvents` are the `SessionEventResponse`s in submission order.
    - `results` has one `TransactionResult` per transaction, in submission order. Drop `scenario` from each through `withoutScenario()` when `ScenarioAccess.canSee(authentication)` is false, as `TransactionController` does.
19. The full name and document number never appear in any response or log line written by this feature. Log only ids, scenario and counts.
20. `scenario` and `source` are never sent to the scoring-service (the pipeline already guarantees this; do not add them to features).

### Docs and tests
21. **Docs**: add one bullet to `AGENTS.md` under "This repo (monedasegura-decision-service)", named **Simulator**. It says:
    - generated traffic goes through `DecisionPipeline.submit` and `SessionEventService.submit` with fresh keys and in time order;
    - randomness comes only from the `RandomGenerator` bean (tests seed it);
    - customers leave the service only through `CustomerMasker`.
22. **Tests**: add `src/test/java/com/monedasegura/decision/simulator/SimulatorTests.java`, a `@SpringBootTest` with Testcontainers, `TestAuth`, a seeded `RandomGenerator` and a JDK `HttpServer` scoring stub that can answer 0.1 or be made unavailable. It covers the acceptance criteria below.
    - Seed customers and their history with `JdbcClient`, inside the last 30 days so the 30-day and 90-day averages agree.
    - Give each test its own customer, or a city name unique to that test, so tests don't interfere.

## Acceptance criteria
1. **NORMAL, count 3** (ADMIN, scoring stub 0.1, a customer with history on one device): returns 201 with `scenario NORMAL` and 3 `results`.
   - Each has `transaction.source = SIMULATOR`, `transaction.scenario = NORMAL`, type DEBIT and verdict APPROVE.
   - Each amount is within [0.5 × avg − 50, 1.5 × avg + 50] of the customer's history average.
   - The `occurredAt` values ascend 15 min apart and none is after the request time.

   Verify in `SimulatorTests`.
2. **CARD_FRAUD, count 3**: 3 results, and the stored rows have `scenario = 'CARD_FRAUD'` and `source = 'SIMULATOR'` (checked with SQL).
   - Every decision has `features.is_night = true` and an amount ≥ 5 × the history average.
   - The first has `features.amount_vs_avg_30d >= 5`.
   - The second has the same amount and counterparty as the first, and `features.same_amount_counterparty_10m >= 1`.

   Verify in `SimulatorTests`.
3. **ATO**: 6 `sessionEvents` (3 LOGIN_FAILED, LOGIN_OK, PASSWORD_CHANGED, DEVICE_REGISTERED, in that order) and 2 TRANSFER results. On each transfer:
   - `features.is_new_device = true`, `features.failed_logins_1h = 3`, `features.password_changed_24h = true` and `features.km_from_home >= 300`;
   - the verdict is BLOCK, with `ATO_FAILED_LOGINS` among the rule hits;
   - all of this holds both with the scoring stub answering and with it unavailable (then `degraded = true`).

   Verify in `SimulatorTests`.
4. **ORIGINATION, other request paths and permissions**:
   - **ORIGINATION without `customerId`**: returns 201, and `customer` is a new id with a masked name (first word plus `X***` words) and `maskedDocument` of the form `****dddd`. A `customer` row exists with `created_at` about 15 min before the request. There are 2 session events and 3 TRANSFER results, each with `features.account_age_days < 1` and an amount between 3,000,000 and 9,000,000.
   - **NORMAL without `customerId`**: 400 `application/problem+json`, naming `customerId`.
   - **Unknown `customerId`**: 404, and no transaction rows are created for that id.
   - **`count` 0 or 51**: 400.
   - **An ANALYST**: 403 on `POST /simulator/runs` and on `GET /customers`.

   Verify in `SimulatorTests`.
5. **Customer search**: with customers seeded in Cali and elsewhere, `GET /customers?q=cali` as ADMIN returns only customers whose `homeCity` is Cali.
   - The items carry masked names and documents, and the body contains no seeded full name or document number.
   - Results are ordered by city, then id.
   - `size=1` gives `size 1`, `page` echoed, `total` equal to the Cali count and one item.
   - `q` equal to a seeded customer's first name finds that customer, and `q` equal to part of a document number finds no one.

   Verify in `SimulatorTests` (or a `CustomerControllerTests` beside it).
6. **Nothing extra reaches scoring**: none of the score requests recorded by the scoring stub during a simulator run contains the keys `scenario` or `source`. Verify in `SimulatorTests`.
7. **Docs**: `AGENTS.md` contains the **Simulator** bullet from requirement 21. Verify with `grep -n "Simulator" AGENTS.md`.

## Out of scope
- Generating data in the app, scheduling or repeating simulations, generating DATASET_FRAUD data, and deleting or resetting simulated data.
- Changing `features.md`, `decision-api.yaml` or any file in `monedasegura-infra`, and changing how any feature is computed in `feature/`.
- Changing `DecisionPipeline`, `SessionEventService` or the rules or migrations. No new Flyway migration is needed.
- Calling the HTTP endpoints `POST /transactions` or `/session-events` from the simulator; call the Java services instead.
- Unmasked customer endpoints, a `GET /customers/{id}`, extra filters or sort options.
- A `Clock` bean, configurable scenario parameters, or any option the issue does not list.
- `factory/checks.sh` and `factory/config.json` (protected).

## Assumptions
1. **ATO uses separate brand-new devices for the session events and for each transfer.** Reason: with the current `is_new_device` definition (features.md, `ProfileFeatures.isNewDevice`), a device seen in an earlier session event or transaction of the customer is no longer new. If the transfers shared the session-event device, or each other's, issue criterion 3 (`is_new_device` true, BLOCK by `ATO_FAILED_LOGINS`) could not hold. A human may prefer to change the feature definition in `monedasegura-infra` instead. **This is a product decision.**
2. **Criterion 2 checks `amount_vs_avg_30d >= 5` on the first CARD_FRAUD charge only, and checks amount ≥ 5 × average on all of them.** Reason: the later charges' 30-day average includes the earlier fraudulent charges, so their ratio can fall below 5 by design of the feature.
3. The CARD_FRAUD burst moves back one day when starting at the most recent 01:00 Bogotá would push later charges past `now`. Reason: the issue forbids future `occurredAt`.
4. `q` matches a substring (contains), case-insensitively. Reason: the issue says "matches" without saying exact or prefix, and contains is the usual picker behaviour while still giving "only Cali" for `q=cali` over the city list.
5. ORIGINATION ignores a supplied `customerId`. Reason: the contract says that scenario creates a brand-new customer.
6. TRANSFERs have a null category and a counterparty from a fixed list of fictitious recipients, and ORIGINATION transfers happen near the new home. Reason: the issue doesn't specify these, and they don't affect any criterion.
7. The ORIGINATION session events are at `now − 14 min` and `now − 13 min`, and the ATO events are at `now − 10 min` to `now − 5 min`, 1 min apart. Reason: this keeps them after `created_at` and before the transfers, in the windows the issue gives.
8. Top counterparties are limited to 3, like the categories. Reason: the issue says "most used" without a number.
9. Results drop `scenario` for callers without `DASHBOARD_READ`, as `POST /transactions` does. Reason: this keeps one visibility rule for ground truth. ADMIN, the only role with `SIMULATOR_RUN` today, sees it.
