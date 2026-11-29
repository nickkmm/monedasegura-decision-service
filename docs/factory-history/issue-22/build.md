STATUS: READY

# Build: Simulator runs and the masked customer picker

## Summary
- Adds `GET /customers`, a masked and paged customer picker. `q` matches the home city or the first name, case-insensitively, with wildcards escaped. The document number is never searched.
- Adds `POST /simulator/runs` for NORMAL, CARD_FRAUD, ATO and ORIGINATION. The traffic is built from the customer's 90-day habits.
- Each run captures `now` once. Every event goes through `DecisionPipeline.submit` or `SessionEventService.submit`, in `occurredAt` order, one at a time, each with a fresh UUID key. A run is not one database transaction.
- All randomness comes from one `RandomGenerator` bean, which `SimulatorTests` (11 tests) replaces with a seeded one.
- Round 1: the first implementation. The gate passes (254 tests). Draft PR #43.

## Changes
- `customer/CustomerController.java` (new): `GET /customers` with `SIMULATOR_RUN`. It takes `q` and `@Valid PageParams`, returns `PageResponse<CustomerResponse>` built with `CustomerMasker.mask`, and escapes `\`, `%` and `_` in `q`. A blank `q` gives `findAll`, sorted by `homeCity` then `id`.
- `customer/CustomerRepository.java`: adds the native `search(pattern, pageable)` query (with a count query). It matches `home_city ILIKE` or the first whitespace word of `full_name ILIKE`, with `ESCAPE '\'`, `ORDER BY home_city, id`.
- `simulator/SimulationScenario.java`: the enum NORMAL, CARD_FRAUD, ATO, ORIGINATION. Any other value, including DATASET_FRAUD, fails JSON parsing and gives 400.
- `simulator/SimulationRequest.java`: `@NotNull scenario`, `customerId`, and `count` limited to 1..50, defaulting to 1.
- `simulator/SimulationResult.java`: the contract's `SimulationResult`, plus `withoutScenario()`.
- `simulator/SimulatorConfiguration.java`: the `RandomGenerator` bean (a thread-safe `java.util.Random`).
- `simulator/City.java`: the 8-city constant and a haversine `km`.
- `simulator/CustomerHabits.java`, `simulator/CustomerHabitsReader.java`: read the habits from Postgres:
  - the average amount over non-BALANCE_QUERY transactions in `[now-90d, now)`, or 150,000 if there are none;
  - the top 3 non-null categories, or `grocery_pos`;
  - the top 3 non-blank counterparties, or a fixed fallback list;
  - the home coordinates;
  - the most used fingerprint across transactions and session events.
- `simulator/SimulatorService.java`: generates the 4 scenarios as written in spec requirements 13-16. It validates `customerId` (400 `FieldValidationException` naming `customerId`, or 404 `NotFoundException`) before generating anything. For ORIGINATION it inserts the customer with `JdbcClient` and `created_at = now-15min`. It logs only the scenario, the customer id and the counts.
- `simulator/SimulatorController.java`: `POST /simulator/runs` with `SIMULATOR_RUN`. Returns 201 and drops `scenario` from the results when `ScenarioAccess.canSee` is false.
- `src/test/java/.../simulator/SimulatorTests.java` (new): the acceptance-criteria tests.
- `AGENTS.md`: the **Simulator** bullet.

## Acceptance criteria
1. [x] NORMAL count 3: `normalRunDecidesApprovedDebitsFromTheCustomersHabits` passes. It checks 201, `scenario NORMAL` and 3 results with SIMULATOR/NORMAL/DEBIT/APPROVE. Amounts are in [0.5·avg−50, 1.5·avg+50] and are multiples of 100. The `occurredAt` values are exactly 15 min apart, and the last is between the request start and end.
2. [x] CARD_FRAUD count 3: `cardFraudIsANightBurstOfLargeOnlineCharges` passes. SQL counts 3 rows with `scenario='CARD_FRAUD' AND source='SIMULATOR'`. Every result has `is_night = true` and amount ≥ 5·avg. The first has `amount_vs_avg_30d >= 5`. The second has the first one's amount and counterparty, and `same_amount_counterparty_10m >= 1`. Charges are 1 to 3 min apart.
3. [x] ATO: both `atoTransfersAreBlockedWhenScoringAnswers` and `atoTransfersAreBlockedWithRulesOnlyWhenScoringIsUnavailable` pass. The session events come in the exact 6-event order, followed by 2 TRANSFERs. Each transfer has `is_new_device = true`, `failed_logins_1h = 3`, `password_changed_24h = true`, `km_from_home >= 300`, verdict BLOCK and `ATO_FAILED_LOGINS` matched. `degraded` is false or true to match the stub.
4. [x] ORIGINATION and the other paths:
   - `originationCreatesANewCustomerWithSessionEventsAndLargeTransfers`: the response shows a new masked customer (`\S+( \S\*\*\*)+`, `\*{4}\d{4}`). The row has `created_at` 15 min before the request, and the body contains neither the full name nor the document. There are 2 session events and 3 TRANSFERs, each with an amount in 3M..9M and `account_age_days < 1`.
   - `normalWithoutCustomerIdIs400NamingIt`: problem+json with `errors[0].field = customerId`.
   - `unknownCustomerIs404AndGeneratesNothing`: no transaction rows and no score calls.
   - `outOfRangeCountOrUnknownScenarioIs400`: 400 for count 0 and 51, for DATASET_FRAUD and for a missing scenario.
   - `anAnalystCannotRunTheSimulatorOrListCustomers`: 403 problem+json on both endpoints.
5. [x] Customer search: `customerSearchMatchesTheCityOrFirstNameAndMasksEveryone` passes.
   - `q=cali` returns only Cali customers, with `total` equal to the SQL count of Cali customers. Items are masked, ordered by id within the city, and no seeded full name or document is in the body.
   - `q=CALI&page=1&size=1` echoes the page and size, gives the same total and one item (the 2nd).
   - `q=xiomara` finds the Pereira customer. `q=4455667` (part of a document), `q=Bustamante` (a surname) and `q=%` find no one.
6. [x] Nothing extra reaches scoring: `scoreRequestsNeverCarryScenarioOrSource` passes. All 3 recorded score bodies lack the `scenario` and `source` keys (top level and features) and the strings `CARD_FRAUD` and `SIMULATOR`.
7. [x] Docs: `grep -n "Simulator" AGENTS.md` prints line 101, `- **Simulator.** ...`.

## Validation
- `./mvnw -B -q test -Dtest=SimulatorTests`: passed, 11 tests, 0 failures.
- `bash <main checkout>/factory/checks.sh` (`./mvnw -B verify`): passed, 254 tests, 0 failures, BUILD SUCCESS.
- `git status --porcelain`: empty after the commits.
- No UI in this repo, so there is no browser check.

## Log
### Round 1
- Implemented the spec as written:
  - the customer picker (native `ILIKE` search with escaping);
  - the simulator package, with a `RandomGenerator` bean, habits read from Postgres and the 4 scenario generators, submitting through the existing pipeline and session-event service;
  - `SimulatorTests`;
  - the AGENTS.md bullet.
- Followed spec Assumptions 1 to 9: separate new devices for the ATO session events and each transfer, and the `amount_vs_avg_30d` check only on the first CARD_FRAUD charge.
- The test history rows are stored with `source = SEED_DATASET`, so that the "nothing generated" checks can count SIMULATOR rows.
- Commits: picker, simulator plus tests, docs. Pushed `factory/016-add-the-simulator-and` and opened draft PR #43 against `develop`.
