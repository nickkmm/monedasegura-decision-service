ESCALATE

## Summary
- Round 1 adds `GET /customers`, a masked and searchable customer picker, and `POST /simulator/runs` for NORMAL, CARD_FRAUD, ATO and ORIGINATION. Every event goes through the existing `DecisionPipeline` and `SessionEventService`.
- The gate passes (254 tests, `GATE: PASS`), both reviews are `VERDICT: PASS` with no findings, and spec criteria 1 to 7 are covered in `SimulatorTests`.
- In ATO the code puts the session events and each transfer on a different new device. The issue says the whole attack is on one new device. The spec calls this a product decision.
- The change also sets up the simulator's access rule (`SIMULATOR_RUN` on both new endpoints). In this project a person has to check that before merging.

## Why
The code is clean and matches the contract. Paths, status codes, the `x-required-permission: SIMULATOR_RUN` access check and masking through `CustomerMasker` are all correct, and I found no bug. But two things need a person: the ATO scenario breaks from the issue, which the spec itself labels a product decision (Assumption 1), and the change adds the simulator's access rule. So the recommendation is to wait for a human check.

## Acceptance criteria
1. NORMAL count 3 gives 3 SIMULATOR/NORMAL DEBIT APPROVE results, with amounts in 0.5 to 1.5 times the average: met. `normalRunDecidesApprovedDebitsFromTheCustomersHabits` passes, and `SimulatorService.normal` uses `average * nextDouble(0.5, 1.5)` 15 min apart, ending at `now`.
2. CARD_FRAUD: `is_night` true, `amount_vs_avg_30d` >= 5, the second charge has `same_amount_counterparty_10m` >= 1, and the stored scenario is CARD_FRAUD: met, with one change. The spec checks `amount_vs_avg_30d >= 5` only on the first charge (Assumption 2) and checks amount >= 5 times the average on all charges. The issue asked for the ratio on every charge. The later charges' 30-day average includes the earlier fraud charges, so their ratio can fall below 5.
3. ATO: 6 session events, 2 transfers with `is_new_device`, `failed_logins_1h = 3`, `password_changed_24h` and `km_from_home >= 300`, and BLOCK by `ATO_FAILED_LOGINS` even with scoring down: met, but only because each transfer gets its own new fingerprint (Assumption 1). I spot-checked this. `assertAtoIsBlocked` in `SimulatorTests` checks all four features, BLOCK, `ATO_FAILED_LOGINS` among the rule hits and `degraded`, and it runs with scoring answering and with it unavailable. `SimulatorService.ato` calls `newFingerprint()` three times: once for the session events and once for each transfer.
4. ORIGINATION without `customerId` gives a new masked customer with `account_age_days < 1`; NORMAL without `customerId` gives 400; an unknown customer gives 404; an ANALYST gets 403: met. Four tests cover these, plus a 400 for `count` 0 or 51 and for DATASET_FRAUD.
5. `GET /customers?q=cali` returns only Cali customers, masked, with correct page meta: met. `customerSearchMatchesTheCityOrFirstNameAndMasksEveryone` passes. `q` is a bound parameter with LIKE wildcards escaped, and the document number is never searched.
6. (spec) No `scenario` or `source` reaches scoring: met. `scoreRequestsNeverCarryScenarioOrSource` passes.
7. (spec) The AGENTS.md Simulator bullet: met (line 101).

## For the human
Recommendation: don't merge yet

Please check and decide these first:

1. **ATO device model (product decision).** The issue says the ATO attack happens "on a brand-new device fingerprint", and data.md §3 describes "new device, then large transactions". The code uses one new device for the 6 session events and a different new device for each of the 2 transfers. The reason is `is_new_device` in `docs/features.md`: it is false once the device has appeared in any earlier event of the customer. If the transfers shared the login device, `ATO_FAILED_LOGINS` (which needs `is_new_device = true`) would never fire. You can accept this simulator behaviour, or change the feature definition or the rule in `monedasegura-infra` and then rework the scenario. Files: `src/main/java/com/monedasegura/decision/simulator/SimulatorService.java` (method `ato`) and spec Assumption 1.
2. **CARD_FRAUD criterion relaxed.** `amount_vs_avg_30d >= 5` is checked only on the first charge (spec Assumption 2), for the same reason: how the feature is defined. Confirm this is acceptable.
3. **Simulator access rule.** Check that `@PreAuthorize("hasAuthority('SIMULATOR_RUN')")` on `SimulatorController.run` and `CustomerController.list` is what you want. It matches `x-required-permission` in `decision-api.yaml`, and the test shows an ANALYST gets 403.
4. **Effect on real data (from the reviews).** A simulator run against an existing customer writes real `SIMULATOR` rows into that customer's history. Those rows feed their later features (for example `amount_vs_avg_30d`). Also, ORIGINATION picks its document numbers from a fixed list of 8 realistic-looking 10-digit values with no uniqueness constraint, so they can match a real seeded customer's document. They are masked everywhere. Decide whether that is acceptable or whether the synthetic documents should look obviously fake.

Files to look at:
- `src/main/java/com/monedasegura/decision/simulator/SimulatorService.java`
- `src/main/java/com/monedasegura/decision/simulator/SimulatorController.java`
- `src/main/java/com/monedasegura/decision/customer/CustomerController.java`
- `src/main/java/com/monedasegura/decision/customer/CustomerRepository.java` (the native `search` query)
- `src/test/java/com/monedasegura/decision/simulator/SimulatorTests.java`

There are no migrations, environment variables, `docker-compose.yml` changes, CI changes or new dependencies.
