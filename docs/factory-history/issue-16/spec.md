# Implement POST /session-events

> Issue #16: Implement POST /session-events

## Summary
- Adds `POST /api/v1/session-events` (`SIMULATOR_RUN`, required `Idempotency-Key`), backed by a reusable `customer.SessionEventService.submit(input, idempotencyKey)`.
- Idempotency works like `POST /transactions`: 201 when new, 200 replay with the stored event, 422 when a key is reused for different fields, and a lost unique-key race is answered as a replay.
- Devices go through the existing `customer.DeviceRegistry`. It is already shared, so nothing needs extracting. An unknown customer is a 400 with an `errors` entry for `customerId`.
- After commit (never on a replay) a `SessionEventCommittedEvent` is published for the later Redis task. No Redis writes, no scoring, no simulator.
- The feature queries already read `session_event`, so the tests check the ATO features and the `ATO_FAILED_LOGINS` seed rule end to end through `POST /transactions`.

## Context
- **Contract** (`<main checkout>/../monedasegura-infra/docs/api/decision-api.yaml`):
  - `/session-events` `post` (operationId `submitSessionEvent`, `x-required-permission: SIMULATOR_RUN`). Responses: 201 / 200 `SessionEvent`, 400, 401, 403, 422. There is no 404.
  - `components/parameters/IdempotencyKey`: header, required, string with minLength 8 and maxLength 64.
  - `SessionEventInput`: required `customerId` (uuid), `deviceFingerprint` (maxLength 64) and `eventType` (`SessionEventType`). Optional `ipAddress` (format ipv4) and `occurredAt` (date-time).
  - `SessionEvent`: `id`, `customerId`, `deviceId`, `eventType`, `ipAddress`, `occurredAt`.
- **Shared docs:**
  - `model.md` §9 "Duplicates" covers the idempotency rules: replay → 200, different body → 422, and a unique-constraint race is answered with the stored result.
  - `features.md` "Write order": insert into `session_event` first, and only later (in a different task) `ZADD` on `cust:{id}:auth`.
- **Schema:** `src/main/resources/db/migration/V1__schema.sql` already has `session_event`, with `idempotency_key varchar(64) NOT NULL UNIQUE`, `ip_address inet` and `occurred_at timestamptz`. No migration is needed.
- **Entities, `customer` package** (`src/main/java/com/monedasegura/decision/customer/`):
  - `SessionEvent.java`: the entity. `ip_address` is mapped with `@ColumnTransformer(read = "host(ip_address)", write = "?::inet")`.
  - `SessionEventRepository.java`: already has `findByIdempotencyKey`.
  - `SessionEventType.java`: `LOGIN_OK`, `LOGIN_FAILED`, `PASSWORD_CHANGED`, `DEVICE_REGISTERED`.
  - `CustomerRepository.java` and `DeviceRepository.java`.
  - `DeviceRegistry.java`: `resolve(fingerprint, os, firstSeenAt)`. It finds a device by fingerprint or registers it, commits that insert on its own and handles the insert race. `decision/DecisionPipeline.java` already uses it, so the issue's "extract a shared `DeviceRegistry`" is already done.
- **Pattern to copy, `POST /transactions`:**
  - `transaction/TransactionController.java` validates the header with `@RequestHeader("Idempotency-Key") @Size(min = 8, max = 64)` and returns `CREATED` or `OK` depending on `Submission.replay()`.
  - `decision/DecisionPipeline.submit` runs in this order:
    1. Replay lookup.
    2. Customer lookup.
    3. Truncate `occurredAt` to microseconds (`storedInstant`).
    4. `DeviceRegistry.resolve`.
    5. Write through a separate `@Transactional` bean (`decision/DecisionWriter.java`).
    6. On `DataIntegrityViolationException`, look the key up again and answer as a replay.
  - `DecisionWriter` publishes `decision/TransactionCommittedEvent` inside the transaction, for `@TransactionalEventListener(phase = AFTER_COMMIT)` listeners.
  - `decision/TransactionQueries.sameTransaction` decides what "equal fields" means: `occurredAt` is compared only when the request gives one.
- **Errors:**
  - `web/ApiExceptionHandler.java` maps bean-validation errors to 400 with `errors: [{field, message}]`, `web/FieldValidationException` (with `Item(field, message)`) to 400 in the same shape, `web/IdempotencyKeyReusedException` to 422 and `AccessDeniedException` to 403.
- **Features fed by session events:**
  - `feature/PostgresRecentActivitySource.java` computes `failed_logins_1h` and `password_changed_24h` from `session_event`. Windows are `[at - w, at)`.
  - `feature/ProfileFeatures.java` counts `session_event` rows for the same customer and device in `is_new_device`, and in `customers_on_device`.
- **Seed rule** (`V2__seed_rbac_and_rules.sql`): `ATO_FAILED_LOGINS` is `failed_logins_1h >= 3 AND is_new_device = true → BLOCK`.
- **Permissions in the seed:** `SIMULATOR_RUN` is held only by `ADMIN`. `ANALYST` and `AUDITOR`, for example, lack it.
- **Tests to copy:** `src/test/java/com/monedasegura/decision/transaction/TransactionIngestionTests.java`.
  - Testcontainers, `rbac.TestAuth`, and an `EventRecorder` `@TestComponent` with `@TransactionalEventListener(AFTER_COMMIT)`.
  - A customer insert helper and a stubbed scoring-service.

## Requirements
1. Add `customer.SessionEventInput`, a record matching the contract:
   - `@NotNull UUID customerId`.
   - `@NotBlank @Size(max = 64) String deviceFingerprint`.
   - `@NotNull SessionEventType eventType`.
   - `String ipAddress`, optional, which must be a dotted-quad IPv4 address when present. Validate with a bean-validation constraint, for example a `@Pattern` that accepts only four octets from 0 to 255. Postgres `inet` would also accept IPv6 and CIDR, so they must be rejected before they reach the database.
   - `Instant occurredAt`, optional.
2. Add `customer.SessionEventResponse`, a record matching the contract's `SessionEvent`: `id`, `customerId`, `deviceId`, `eventType`, `ipAddress`, `occurredAt`. It is built from a stored `SessionEvent`.
3. Add `customer.SessionEventService` with a public `submit(SessionEventInput input, String idempotencyKey)`. It returns the response plus a replay flag (a small record, for example `SessionEventSubmission(SessionEventResponse event, boolean replay)`). It does the following, in this order:
   1. **Replay lookup.** Look up the key with `SessionEventRepository.findByIdempotencyKey`.
      - When the key exists and the stored event has the same `customerId`, device fingerprint, `eventType`, `ipAddress` and `occurredAt`, return it as a replay. `occurredAt` is compared only when the input gives one, at microsecond precision, like `TransactionQueries.sameTransaction`.
      - When the key exists and the fields differ, throw `IdempotencyKeyReusedException`.
   2. **Customer lookup.** Load the customer. If it does not exist, throw `FieldValidationException` with one item for the field `customerId`, which gives a 400. This happens before any device is registered.
   3. **Timestamp.** `occurredAt` is the input value or `Instant.now()`, truncated to microseconds.
   4. **Device.** Resolve it with the existing `DeviceRegistry.resolve(fingerprint, null, occurredAt)`. An unknown fingerprint creates a device with `os` null and `first_seen_at = occurredAt`. Don't duplicate the find-or-create logic.
   5. **Write.** Persist the `SessionEvent` through a separate `@Transactional` bean (for example `customer.SessionEventWriter`), so the transaction proxy applies. It flushes the insert (`saveAndFlush`) and publishes `SessionEventCommittedEvent` inside the same transaction.
   6. **Race.** If the write throws `DataIntegrityViolationException`, look the key up again and apply step 1. Equal fields return a replay; different fields return a 422. If the key is still not found, rethrow.
4. Add `customer.SessionEventCommittedEvent(UUID sessionEventId, UUID customerId, SessionEventType eventType, Instant occurredAt)`, with a Javadoc like `TransactionCommittedEvent` (published inside the write transaction; listen with `AFTER_COMMIT`). It is published only when a new row is written, never on a replay. It reaches `AFTER_COMMIT` listeners only if the insert commits.
5. Add `POST /session-events`. The base path `/api/v1` comes from the existing config. Use a controller in the `customer` package, for example `customer.SessionEventController`:
   - It is guarded with `@PreAuthorize("hasAuthority('SIMULATOR_RUN')")`.
   - It takes `@RequestHeader("Idempotency-Key") @Size(min = 8, max = 64) String idempotencyKey` and `@Valid @RequestBody SessionEventInput`.
   - It responds 201 with the `SessionEvent` body for a new event and 200 for a replay, like `TransactionController.submit`.
6. Validation failures (missing required fields, a fingerprint over 64 characters, a non-IPv4 `ipAddress`, an unknown customer) return 400 `application/problem+json` with an `errors` entry whose `field` names the offending field. The existing `ApiExceptionHandler` produces this; don't add new handlers.
7. Add `src/test/java/com/monedasegura/decision/customer/SessionEventTests.java`, an integration test copying `TransactionIngestionTests`:
   - Testcontainers config, `@Import(TestAuth.class)` and an `AFTER_COMMIT` event recorder.
   - A stub scoring-service, since the ATO tests submit transactions.
   - It covers every acceptance criterion below.
8. `AGENTS.md`, under "This repo (monedasegura-decision-service)": add one bullet saying that session events are submitted through `customer.SessionEventService.submit`, that devices are resolved through `customer.DeviceRegistry`, and that post-commit work listens to `SessionEventCommittedEvent`.

## Acceptance criteria
1. **New event.** `POST /api/v1/session-events` as an `ADMIN` user, with a new key and a body of `customerId` (existing), `deviceFingerprint`, `eventType: LOGIN_FAILED`, `ipAddress: "10.0.0.7"` and `occurredAt`. It returns 201 with a non-null `id` and `deviceId`, the same `customerId` and `eventType`, `ipAddress` `"10.0.0.7"` and the sent `occurredAt`. One `session_event` row exists for that key. Verified by a test in `SessionEventTests`.
2. **Replay.** Sending the same body with the same key again returns 200 with the identical body (same `id`), and there is still exactly one `session_event` row for that key. Verified by a test.
3. **Key reused.** The same key with a different `eventType`, or a different `deviceFingerprint`, returns 422 `application/problem+json`, and the stored row is unchanged. Verified by a test.
4. **Unknown customer.** A random `customerId` returns 400 with an `errors` entry whose `field` is `customerId`, and no `session_event` row is written. Verified by a test.
5. **Bad IP address.** `ipAddress` of `"not-an-ip"`, `"2001:db8::1"` and `"10.0.0.0/8"` each return 400 with an `errors` entry whose `field` is `ipAddress`. Omitting `ipAddress` returns 201 with no IP stored. Verified by a test.
6. **Missing or oversized fields.** A missing `eventType` or `customerId`, or a 65-character `deviceFingerprint`, returns 400 with an `errors` entry for that field. Verified by a test.
7. **Default timestamp and device.** Omitting `occurredAt` returns 201 with an `occurredAt` between the request's start and end times.
   - When the fingerprint was unknown, a `device` row is created with `os` NULL and `first_seen_at` equal to the event's `occurredAt`.
   - A second event with the same fingerprint reuses the same `deviceId`.
   - Verified by a test.
8. **ATO features.** The test posts three `LOGIN_FAILED` events and one `PASSWORD_CHANGED` event for a customer on device A. It then `POST /transactions` 5 minutes after the last event for the same customer on a new device B. The transaction's decision shows:
   - `featuresJson.failed_logins_1h` 3;
   - `featuresJson.password_changed_24h` true;
   - `featuresJson.is_new_device` true;
   - `verdict` `BLOCK`;
   - a matched rule hit for `ATO_FAILED_LOGINS`.
   Verified by a test.
9. **Device known from a session event.** A transaction for a customer on a device that appears only in an earlier session event of that same customer has `featuresJson.is_new_device` false. Verified by a test.
10. **Committed event.** After a 201, the test's `AFTER_COMMIT` recorder has received exactly one `SessionEventCommittedEvent`, with the returned `id`, `customerId`, `eventType` and `occurredAt`. After a 200 replay (and after a 422 or 400), no further event is recorded. Verified by a test.
11. **Concurrent duplicates.** Two concurrent submissions with the same key and body both succeed, one with 201 and one with 200 (or both see the same stored event). Exactly one row and one `SessionEventCommittedEvent` result. Verified by a test that calls `SessionEventService.submit` from two threads, or by a test that forces the `DataIntegrityViolationException` path.
12. **Authorization.**
    - A user whose roles lack `SIMULATOR_RUN` (for example `TestAuth.createUser(RoleCode.ANALYST)`) gets 403 problem+json and no row is written.
    - A request without a token gets 401.
    - Verified by a test.
13. **Header.** A missing `Idempotency-Key` header, or one shorter than 8 characters, returns 400. Verified by a test.
14. **AGENTS.md.** `AGENTS.md` contains the new bullet that names `SessionEventService`, `DeviceRegistry` and `SessionEventCommittedEvent`. Check it with `grep -n "SessionEventService" AGENTS.md`.

## Out of scope
- Scoring session events, or calling the scoring-service from this path.
- Any Redis write (`ZADD` on `cust:{id}:auth`), and any listener of `SessionEventCommittedEvent` in main code. The Redis task adds that.
- The simulator, and any `GET` endpoint for session events.
- Changing `DeviceRegistry`'s behaviour, `PostgresRecentActivitySource` or `ProfileFeatures`, or the feature definitions.
- New Flyway migrations, or changes to `V1`/`V2`. Changes to the shared docs in `monedasegura-infra`.
- A generic idempotency framework shared with `POST /transactions`, or refactoring `DecisionPipeline`/`TransactionQueries`.
- Accepting IPv6 or CIDR in `ipAddress`.
- Editing `factory/checks.sh` or `factory/config.json`.

## Assumptions
- **No `DeviceRegistry` extraction.** `customer.DeviceRegistry` already exists and is used by `DecisionPipeline`, so the issue's extraction step is already done.
- **Fields compared on replay.** These are `customerId`, `deviceFingerprint`, `eventType` and `ipAddress`, with `occurredAt` only when the request sends it. This mirrors `TransactionQueries.sameTransaction`, so a retry that relies on the server-time default still replays.
- **Unknown customer goes through `FieldValidationException`.** It is checked after the replay lookup and before device registration, so an unknown customer never creates a device row. This gives the contract's 400 shape without a new exception type.
- **Device `os` is null.** A device first seen in a session event gets `os` null, as the issue states. An existing device's `os` is never touched.
- **Controller in `customer`.** The controller lives in the `customer` package next to the service. The contract tags it `transactions`, but the issue puts the service in `customer`, and the location is an internal choice.
- **Strict IPv4.** `ipAddress` validation accepts only dotted-quad IPv4 (each octet 0 to 255) because the contract says `format: ipv4`. Leading-zero octets may be rejected.
- **Microsecond timestamps.** `occurredAt` is truncated to microseconds before storing, as `DecisionPipeline.storedInstant` does, because Postgres keeps microseconds and replays compare at that precision.
