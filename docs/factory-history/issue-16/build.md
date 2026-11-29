STATUS: READY

# Build: Implement POST /session-events

## Summary
- Adds `POST /api/v1/session-events` (`SIMULATOR_RUN`, required `Idempotency-Key` 8..64), backed by `customer.SessionEventService.submit(input, idempotencyKey)`.
- Idempotency like `POST /transactions`: 201 new, 200 replay, 422 key reused with different fields, and a unique-key race is answered as a replay.
- Devices go through the existing `customer.DeviceRegistry`. An unknown customer is a 400 on `customerId`, and `ipAddress` must be a dotted-quad IPv4 address.
- `SessionEventCommittedEvent` is published inside the write transaction, only for new rows.
- 13 integration tests in `SessionEventTests`, including the ATO features and the `ATO_FAILED_LOGINS` rule end to end. Draft PR #38.
- Round 3: merged `origin/develop` (PRs #39 and #40) and resolved the conflicts as the feedback asked. `SessionEventResponse` is now develop's single class, used by both the case detail and `POST /session-events`.

## Changes
- `customer/SessionEventInput.java`: the contract's input record with bean validation. `ipAddress` uses a `@Pattern` that accepts only four octets from 0 to 255.
- `customer/SessionEventResponse.java`: develop already added this class for the case detail. Since round 3 the branch uses develop's version unchanged, with `ipAddress` `@JsonInclude(NON_NULL)`, for both endpoints. The diff against `origin/develop` no longer touches this file.
- `customer/SessionEventSubmission.java`: `(event, replay)`.
- `customer/SessionEventCommittedEvent.java`: `(sessionEventId, customerId, eventType, occurredAt)`, with Javadoc saying to listen `AFTER_COMMIT`.
- `customer/SessionEventService.java`: runs replay lookup, customer lookup (`FieldValidationException` on `customerId`), timestamp truncated to micros, `DeviceRegistry.resolve(fp, null, occurredAt)`, write, then replay on `DataIntegrityViolationException`. Replays compare customer, fingerprint, type and IP, plus `occurredAt` only when the input gives one.
- `customer/SessionEventWriter.java`: a `@Transactional` `saveAndFlush` that publishes the committed event.
- `customer/SessionEventController.java`: `POST /session-events`, `@PreAuthorize("hasAuthority('SIMULATOR_RUN')")`. Returns 201 for a new event and 200 for a replay.
- `customer/SessionEventRepository.java`: adds `@EntityGraph(attributePaths = "device")` to the existing `findByIdempotencyKey`, next to develop's `findInWindow`, which the merge kept. With `open-in-view: false`, the replay check reads the device fingerprint outside a transaction, so the device has to load with the event.
- `src/test/java/.../customer/SessionEventTests.java`: the integration tests.
- `AGENTS.md`: a new "Session events" bullet naming `SessionEventService`, `DeviceRegistry` and `SessionEventCommittedEvent`. It sits after develop's Cases and Kafka bullets.

## Acceptance criteria
1. [x] New event, 201 with every field and one row: `aNewEventIs201AndStoresOneRow`. It also checks that `host(ip_address)` is `10.0.0.7`.
2. [x] Replay, 200 with an identical body and still one row: `replayIs200WithTheStoredEvent`.
3. [x] Key reused with a different `eventType` or `deviceFingerprint`, 422 problem+json and the row unchanged: `aReusedKeyWithDifferentFieldsIs422`.
4. [x] Unknown customer, 400 with `errors[].field = customerId`, no session_event row and no device row: `anUnknownCustomerIs400OnCustomerId`.
5. [x] `not-an-ip`, `2001:db8::1`, `10.0.0.0/8` (and `256.1.1.1`) each give a 400 on `ipAddress`. Omitting the IP gives 201 with `ip_address IS NULL`, and since round 3 the response leaves `ipAddress` out entirely: `anIpAddressMustBeIpv4`.
6. [x] A missing `eventType` or `customerId`, or a 65-character fingerprint, each give a 400 naming that field: `missingOrOversizedFieldsAre400`.
7. [x] Default `occurredAt` falls within the request window. The new device has `os` NULL and `first_seen_at = occurredAt`, and the same fingerprint reuses its `deviceId`: `theDefaultTimestampRegistersTheDeviceAndAKnownFingerprintIsReused`.
8. [x] ATO: 3 `LOGIN_FAILED` and 1 `PASSWORD_CHANGED` on device A, then a transaction 5 minutes later on new device B. It shows `failed_logins_1h` 3, `password_changed_24h` true, `is_new_device` true, `BLOCK`, and a matched `ATO_FAILED_LOGINS` hit: `failedLoginsAndAPasswordChangeBlockATransactionOnANewDevice`.
9. [x] A device seen only in an earlier session event of the same customer gives `is_new_device` false: `aDeviceSeenOnlyInASessionEventIsNotNew`.
10. [x] Exactly one committed event with the returned id, customerId, eventType and occurredAt. A later 200, 422 or 400 records nothing new: `theCommittedEventIsPublishedOnlyForANewRow`.
11. [x] Two threads call `SessionEventService.submit` with the same key and input: one returns `replay=false` and the other `replay=true`, with equal events, one row and one committed event: `concurrentDuplicatesStoreOneRow`. The log shows the duplicate-key violation path being taken.
12. [x] `ANALYST` gets 403 problem+json, no token gets 401, and no row is written: `withoutSimulatorRunIs403AndWithoutATokenIs401`.
13. [x] A missing header or a 7-character key gives 400 problem+json: `aMissingOrShortIdempotencyKeyIs400`.
14. [x] `grep -n "SessionEventService" AGENTS.md` returns line 100 after the round-3 merge, the new bullet, which also names `DeviceRegistry` and `SessionEventCommittedEvent`.

## Validation
- `./mvnw -B verify -Dtest=SessionEventTests`: 13 tests, 0 failures.
- `bash <main checkout>/factory/checks.sh` from the worktree: BUILD SUCCESS, 185 tests, 0 failures or errors.
- No formatter or linter is configured in `pom.xml`, so none was run.
- Round 2: reran `bash <main checkout>/factory/checks.sh` from the worktree on the unchanged commit `946492c`. BUILD SUCCESS, 185 tests, 0 failures or errors, exit 0.
- Round 3: after the merge, `bash <main checkout>/factory/checks.sh` from the worktree on `a4574d7` gives BUILD SUCCESS, 219 tests, 0 failures or errors, exit 0. That includes `SessionEventTests` (13) and develop's `CaseDetailTests` (6).

## Log
### Round 1
- Implemented the spec in the `customer` package, reusing `DeviceRegistry` without changing it.
- Added an `@EntityGraph` on `SessionEventRepository.findByIdempotencyKey` so the replay comparison can read the device fingerprint with `open-in-view: false`. The existing callers are tests, and their behaviour is unchanged.
- Wrote `SessionEventTests` (13 tests), updated `AGENTS.md`, and the gate passed.
- Made two commits, pushed, and opened draft PR #38 against `develop`.

### Round 2
- Gate failure (round-1/checks.md): all 185 tests passed, but `spring-boot-maven-plugin:repackage` failed with "Error reading archive file: zip END header not found". Nothing in the code caused this: the jar in `target/` was corrupt. The gate's run (finished 14:23:39) overlapped with my own round-1 `checks.sh` run in the same worktree. Both were writing `target/decision-service-0.0.1-SNAPSHOT.jar`, so repackage read a half-written jar.
- Fix: no code change was needed. I reran `factory/checks.sh` alone on the same commit `946492c`, and it passed (BUILD SUCCESS, exit 0). The branch already holds that commit, so there was nothing new to push. No other build is running in this worktree.

### Round 3
- Feedback 1 (`@nickkmm`): bring the branch up to date with `origin/develop` (PRs #39 and #40 merged) and resolve the conflicts, with no other changes.
  - Merged `origin/develop` into the branch (`a4574d7`).
  - `AGENTS.md`: kept every bullet, in the order Cases, Kafka, Session events.
  - `customer/SessionEventResponse.java`: kept a single class, develop's version unchanged. It has the same fields as mine, plus `@JsonInclude(NON_NULL)` on `ipAddress`. The case detail JSON is unchanged.
  - `POST /session-events` JSON is unchanged whenever an IP is sent. With no IP, the response now leaves `ipAddress` out instead of sending `"ipAddress": null`.
  - One class can't keep both behaviours, and the endpoint was never released. The contract's `SessionEvent` lists `ipAddress` as optional and not nullable, so leaving it out matches the contract.
  - I updated the one test assertion in `anIpAddressMustBeIpv4` from `get("ipAddress").isNull()` to `has("ipAddress")` false.
  - `SessionEventRepository.java` auto-merged: develop's `findInWindow` and my `@EntityGraph` are both kept.
- Nothing else changed. `checks.sh` passed (219 tests), the merge commit is pushed, and the worktree is clean.
