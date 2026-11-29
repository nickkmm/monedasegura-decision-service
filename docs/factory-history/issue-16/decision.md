ESCALATE

## Summary
- Adds `POST /api/v1/session-events` (`SIMULATOR_RUN`, required `Idempotency-Key`), backed by a reusable `customer.SessionEventService.submit`. Idempotency works the same way as `POST /transactions`: 201 for a new event, 200 for a replay, 422 for a reused key, and a lost race is answered as a replay.
- It reuses the existing `customer.DeviceRegistry`. A `SessionEventCommittedEvent` is published after commit, only when a new row is written.
- Round 1 failed the gate on a corrupt jar: two builds were writing to the same `target/` at once. Round 2 reran the checks on the same commit `946492c` and they passed (185 tests, 13 in `SessionEventTests`).
- Both round-2 reviews (code and security) say PASS with no findings. Their Notes describe no real problem.
- No migration, dependency, environment variable, CI or compose change. The contract is implemented as written.

## Why
Every acceptance criterion is met and covered by a named test. The final gate passed and both reviews passed. The diff is small (9 main and test files plus one AGENTS.md bullet) and stays inside intake's Scope. A person merges every PR in this project, so this is an escalation with a recommendation to merge. Nothing in the change sets off a don't-merge check. The endpoint uses an existing permission through `@PreAuthorize`; it does not change JWT handling or any permission definition.

## Acceptance criteria
1. New event, 201 with every field and one row: met (`aNewEventIs201AndStoresOneRow`).
2. Replay, 200 with the identical body and one row: met (`replayIs200WithTheStoredEvent`). I spot-checked `SessionEventService.replay`/`sameEvent`: the stored event is returned only when customer, fingerprint, type and IP all match, and `occurredAt` too when the request sends one.
3. Reused key with a different type or fingerprint, 422 and the row unchanged: met (`aReusedKeyWithDifferentFieldsIs422`).
4. Unknown customer, 400 on `customerId` with no rows written: met. The customer lookup runs before `DeviceRegistry.resolve`, as I confirmed in the diff.
5. Non-IPv4, IPv6 or CIDR `ipAddress` gives 400, and leaving it out gives 201 with a null IP: met (a strict dotted-quad `@Pattern` on `SessionEventInput`, tested by `anIpAddressMustBeIpv4`).
6. A missing or oversized field gives 400 naming that field: met (`missingOrOversizedFieldsAre400`).
7. The default timestamp, a new device with `os` null and `first_seen_at = occurredAt`, and a known fingerprint reusing its device: met (`theDefaultTimestampRegistersTheDeviceAndAKnownFingerprintIsReused`).
8. ATO, where 3 `LOGIN_FAILED` and 1 `PASSWORD_CHANGED` lead to `failed_logins_1h` 3, `password_changed_24h` true, a new device, `BLOCK` and an `ATO_FAILED_LOGINS` hit: met. I spot-checked the test (lines 258-286): the transaction comes 300 s after the last event, on a new device.
9. A device seen only in a session event gives `is_new_device` false: met (`aDeviceSeenOnlyInASessionEventIsNotNew`).
10. Exactly one committed event after commit, and none on a 200, 422 or 400: met (`theCommittedEventIsPublishedOnlyForANewRow`). The event is published from inside the `@Transactional` `SessionEventWriter`.
11. Two concurrent duplicates give one row and one event: met (`concurrentDuplicatesStoreOneRow`).
12. 403 without `SIMULATOR_RUN` (ANALYST), 401 without a token, and no row written: met (`withoutSimulatorRunIs403AndWithoutATokenIs401`).
13. A missing or short `Idempotency-Key` gives 400: met (`aMissingOrShortIdempotencyKeyIs400`).
14. The AGENTS.md bullet names `SessionEventService`, `DeviceRegistry` and `SessionEventCommittedEvent`: met (I saw it in the diff).

## For the human
Recommendation: merge

- Escalated only because a person always merges in this project. No ESCALATE or don't-merge check applies. There is no migration, environment variable, `docker-compose.yml`, CI, dependency, JWT or permission-definition change. The endpoint matches `decision-api.yaml` `/session-events`.
- Worth a quick look:
  - `src/main/java/com/monedasegura/decision/customer/SessionEventService.java`: replay equality, and the order of the customer check before the device is registered.
  - `src/main/java/com/monedasegura/decision/customer/SessionEventInput.java`: the IPv4 regex. It rejects leading-zero octets, as the spec assumed.
  - `src/main/java/com/monedasegura/decision/customer/SessionEventRepository.java`: the new `@EntityGraph(attributePaths = "device")` on `findByIdempotencyKey`, which loads the device together with the event.
- Small judgment call: the controller lives in `customer`, while the contract tags the operation `transactions`. The spec calls this an internal choice, and it doesn't affect the API.
