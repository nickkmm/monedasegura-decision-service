ESCALATE

## Summary
- Adds `POST /api/v1/session-events` (`SIMULATOR_RUN`, required `Idempotency-Key`), backed by a reusable `customer.SessionEventService.submit`. It is idempotent: 201 for a new event, 200 for a replay, 422 when a key is reused for a different body, and a lost race is answered as a replay. It uses the existing `DeviceRegistry`, and `SessionEventCommittedEvent` is published after commit, only for new rows.
- Round 3 did only what feedback-1 asked. It merged `origin/develop` (PRs #39 and #40), kept the Cases, Kafka and Session events bullets in AGENTS.md, and kept a single `SessionEventResponse` (develop's version).
- The final gate passed on `a4574d7` (219 tests, 13 of them in `SessionEventTests`). Both round-3 reviews are PASS with no findings.
- One small difference from the feedback: when no IP is sent, `POST /session-events` now leaves `ipAddress` out instead of returning `"ipAddress": null`. This matches the contract.
- No migration, environment variable, dependency, compose, CI, JWT or permission-definition change.

## Why
Every acceptance criterion is met and covered by a named test. The final round's gate and both reviews pass, and the diff stays inside intake's Scope (7 small main files, one test class and one AGENTS.md bullet). A person merges every PR in this project. No don't-merge check applies: the endpoint uses an existing permission through `@PreAuthorize` and doesn't change JWT handling or any permission. The one Note, the omitted null `ipAddress`, matches the contract and is not a real problem.

## Acceptance criteria
1. New event gives 201 with every field and one row: met (`aNewEventIs201AndStoresOneRow`).
2. Replay gives 200 with the identical body and still one row: met (`replayIs200WithTheStoredEvent`). I read `SessionEventService.sameEvent`. It compares customer, fingerprint, type and IP, plus `occurredAt` at microsecond precision when the request sends one.
3. A reused key with a different type or fingerprint gives 422 and leaves the row unchanged: met (`aReusedKeyWithDifferentFieldsIs422`).
4. Unknown customer gives 400 on `customerId` with no rows written: met. In the diff, the customer lookup runs before `DeviceRegistry.resolve`.
5. A non-IPv4, IPv6 or CIDR `ipAddress` gives 400, and leaving it out gives 201 with a null IP stored: met. There is a strict dotted-quad `@Pattern` on `SessionEventInput`, and `anIpAddressMustBeIpv4` asserts that `ipAddress` is absent from the response.
6. A missing or oversized field gives 400 naming that field: met (`missingOrOversizedFieldsAre400`).
7. The default timestamp, a new device with `os` null and `first_seen_at = occurredAt`, and a known fingerprint reusing its device: met (`theDefaultTimestampRegistersTheDeviceAndAKnownFingerprintIsReused`).
8. ATO features and the `ATO_FAILED_LOGINS` block: met. I spot-checked the test at `SessionEventTests.java:258-287`. It posts 3 `LOGIN_FAILED` and 1 `PASSWORD_CHANGED` on device A, then a transaction 300 s after the last event on a new device. It asserts `failed_logins_1h` 3, `password_changed_24h` true, `is_new_device` true, `BLOCK`, and a matched `ATO_FAILED_LOGINS` hit.
9. A device seen only in a session event gives `is_new_device` false: met (`aDeviceSeenOnlyInASessionEventIsNotNew`).
10. A committed event is recorded after a 201 and none after a 200, 422 or 400: met (`theCommittedEventIsPublishedOnlyForANewRow`). It is published inside the `@Transactional` `SessionEventWriter`.
11. Concurrent duplicates give one row and one event: met (`concurrentDuplicatesStoreOneRow`).
12. 403 without `SIMULATOR_RUN`, 401 without a token, and no row written: met (`withoutSimulatorRunIs403AndWithoutATokenIs401`).
13. A missing or short `Idempotency-Key` gives 400: met (`aMissingOrShortIdempotencyKeyIs400`).
14. The AGENTS.md bullet names `SessionEventService`, `DeviceRegistry` and `SessionEventCommittedEvent`: met (seen in the diff).

## For the human
Recommendation: merge

- This is escalated only because a person always merges in this project. No ESCALATE or don't-merge check applies. The endpoint matches `/session-events` in `monedasegura-infra/docs/api/decision-api.yaml`.
- One thing to confirm. Your feedback asked to keep a single `SessionEventResponse` "without changing the JSON either endpoint returns". Develop's class has `@JsonInclude(NON_NULL)` on `ipAddress`, so a session event stored without an IP now leaves `ipAddress` out of the response instead of returning `null`. The case detail JSON is unchanged. The contract's `SessionEvent` has `ipAddress` as an optional, non-nullable string, so leaving it out is the contract-correct form, and `POST /session-events` was never released. If you want `null` instead, say so and the factory will add a second type.
- Files worth a quick look:
  - `src/main/java/com/monedasegura/decision/customer/SessionEventService.java`: the replay equality, and the customer check that runs before the device is registered.
  - `src/main/java/com/monedasegura/decision/customer/SessionEventInput.java`: the IPv4 regex. It rejects leading-zero octets.
  - `src/main/java/com/monedasegura/decision/customer/SessionEventRepository.java`: the `@EntityGraph(attributePaths = "device")` on `findByIdempotencyKey`.
  - `src/main/java/com/monedasegura/decision/customer/SessionEventResponse.java`: develop's class, now shared by both endpoints.
