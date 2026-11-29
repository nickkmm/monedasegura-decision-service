VERDICT: PASS

## Summary
- This round adds `POST /transactions` (`SIMULATOR_RUN`) and `GET /transactions/{id}` (`CASE_READ`). Both use `hasAuthority`, never roles, and both have 403 tests.
- `source` and `scenario` are fixed on the server (`SIMULATOR` / `NORMAL`), so a client can't send ground truth. `scenario` is never a feature and never goes to the scoring-service, and it is returned only to callers with `DASHBOARD_READ`.
- Customer personal data goes out only through `CustomerMasker`. There is no `fullName` or `documentNumber` in any response, and the new code adds no logging.
- `Idempotency-Key` is validated (8 to 64 characters). A reused key with a different body gets 422 and nothing is stored. Inserts go through JPA with bound parameters, so there is no SQL, shell or path injection.
- No new dependencies, no config changes, and no secrets in the commits (the test tokens are minted at runtime through `JwtTokenIssuer`).

## Findings
None.

## Notes
- `decision/TransactionQueries.java:595` `Idempotency-Key` is global, not scoped per caller. Another `SIMULATOR_RUN` holder who reuses a key with the identical body gets the stored result, including `caseId`. With a different body they get a 422, which tells them the key exists. They must already know the whole body, and `SIMULATOR_RUN` is a privileged permission, so the risk is low. If the contract intends per-user keys, scope the lookup to the caller later.
- `transaction/TransactionInput.java:842` `occurredAt` is set by the client and not bounded. A caller could backdate or future-date a transaction to move the velocity and recency features. The contract allows this and only `SIMULATOR_RUN` holders can submit. Consider a clock-skew bound once real (non-simulator) ingestion exists.
- `customer/DeviceRegistry.java:110` A new `device` row is committed before the transaction write. An authenticated caller can create device rows that no transaction uses. This is harmless and limited by the permission, but there is no rate limit on `POST /transactions` (the same as other endpoints today).
- `GET /transactions/{id}` lets any `CASE_READ` holder read any transaction. This matches the contract (analysts read across customers), and the customer data is masked. `homeCity` is unmasked, as the contract asks.
- `web/ApiExceptionHandler.handleUnexpected` logs a rethrown non-duplicate `DataIntegrityViolationException` from the write path. The Postgres detail could include the device fingerprint or the idempotency key, but never the customer's name or document. This handler was already there.
