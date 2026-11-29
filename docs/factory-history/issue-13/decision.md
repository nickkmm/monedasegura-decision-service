ESCALATE

## Summary
- Issue #13 is built in one round: `DecisionPipeline.submit` handles idempotency, customer and device lookup, features, scoring through the breaker, rules, one `@Transactional` write and the after-commit events. It also adds `POST /transactions` and `GET /transactions/{id}`.
- Gate passed: `./mvnw -B verify` is green with 148 tests (13 ingestion tests and 4 masker tests). The code review and the security review both PASS with no findings.
- All 9 acceptance criteria are met and the change stays inside intake's Scope. It has no migration, no new dependency, and no config, CI or docker-compose change.
- A person still has to check it, because it adds permission-gated endpoints (`SIMULATOR_RUN`, `CASE_READ`) and shows `scenario` based on `DASHBOARD_READ`. Both fall under the project rule on permissions. The spec also leaves one product question open about which roles see `scenario`.

## Why
The build matches the spec and the `decision-api.yaml` contract (paths, 201/200/422/404/400, the `Idempotency-Key` 8 to 64 rule, `scenario` left out without `DASHBOARD_READ`, the masked customer). The evidence is convincing. Still, it touches permissions and access to ground truth, and this project says a person must check that before merging. The spec also writes down the ANALYST/`DASHBOARD_READ` question as a product question to escalate.

## Acceptance criteria
1. BLOCK path: met. `blockPathStoresTheTransactionDecisionHitsAndCase` checks the response fields, 5 hits, 19 features, latency under 500 ms, and the row counts in SQL. `DecisionWriter` writes everything in one transaction and opens an OPEN, unassigned case when the verdict is not APPROVE.
2. Replay and 422: met. `replayReturnsTheStoredResultAndADifferentBodyIs422` checks that the replay body is identical, the row counts don't change, and the original amount is kept. `TransactionQueries.replay` runs before any write.
3. Degraded: met. `unavailableScoringDecidesWithRulesOnly` checks the 503 stub, `degraded = true`, null score and model, APPROVE, and `model_version_id` NULL in the database.
4. BALANCE_QUERY, 404 and 400: met. Tests cover `decision: null` with no decision row, the unknown customer storing nothing, and a missing or 7-character key returning 400.
5. Devices: met. `anUnseenFingerprintRegistersOneDevice` checks os, `first_seen_at`, `is_new_device` true then false, and a single device row.
6. Masking and visibility: met. I checked this one myself. `CustomerMasker.mask` is the only way a `CustomerResponse` is built. `TransactionResponse.scenario` is `NON_NULL` and is dropped through `withoutScenario()` when the caller lacks `DASHBOARD_READ`. The test asserts there is no `scenario` key for a token that has only `CASE_READ`, a 403 without `CASE_READ`, and a 403 for an ANALYST POST. The contract (lines 945 to 947) agrees.
7. Events: met. A test-only AFTER_COMMIT listener shows 1+1 events for a decided POST, +1 transaction event for BALANCE_QUERY, and nothing on a replay or a 422.
8. Masker unit test: met. I read `CustomerMaskerTests` and the code: the first word is kept, the other words become first code point + `***`, whitespace runs are collapsed, and the document becomes `****` + the last 4 characters.
9. Docs: met. `AGENTS.md` now has the **Decisions** bullet.

## For the human
Recommendation: don't merge yet

The code looks correct and complete. Under this project's rules, a change that touches permissions needs your check first. Please check and decide:

1. **Permissions on the new endpoints.** `src/main/java/com/monedasegura/decision/transaction/TransactionController.java`: `POST /transactions` requires `hasAuthority('SIMULATOR_RUN')`, `GET /transactions/{transactionId}` requires `hasAuthority('CASE_READ')`, and `canSeeScenario` returns `scenario` only to `DASHBOARD_READ` holders. Confirm this matches what you intend.
2. **Product decision on `scenario`.** Every seeded role with `CASE_READ` (including ANALYST) also has `DASHBOARD_READ`, so analysts do see the ground-truth `scenario` today. The issue's example expected them not to. The build follows the docs and tests the hidden case with a token that carries only `CASE_READ`. Decide whether ANALYST should lose `DASHBOARD_READ`. If so, that is a separate change to the role catalog and the docs, not to this PR.
3. **Idempotency scope (security note, low risk).** Keys are global, not scoped to the caller (`decision/TransactionQueries.java`, `replay`). Another `SIMULATOR_RUN` holder who reuses a key with the same body gets the stored result. Fine for the MVP if you agree.
4. **Entity id change.** `transaction/Transaction.java` no longer uses `@GeneratedValue`. The id is assigned up front, with a `@PrePersist` fallback. No migration is involved, but check that nothing else depends on generated ids.

Also worth a look: `decision/DecisionPipeline.java`, `decision/DecisionWriter.java` (the transaction boundary and when `latency_ms` is measured), `customer/CustomerMasker.java`, `customer/DeviceRegistry.java` (the device row commits before the transaction) and `transaction/TransactionIngestionTests.java`.
