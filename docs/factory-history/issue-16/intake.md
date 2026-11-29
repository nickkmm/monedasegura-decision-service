DECISION: ACCEPT
RISK: medium
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: `POST /session-events` with idempotent storage in `session_event`, plus a reusable `SessionEventService` in `customer`.
- The contract (`/session-events`, `SessionEventInput`, `SessionEvent`), the `session_event` table (V1, unique `idempotency_key`) and the entity already exist, so no shared-doc change is needed.
- The dependency #13 (`POST /transactions`) is merged (PR #37), and the Postgres feature queries already read `session_event`, so the ATO criteria can be tested end to end.
- Risk is medium: an authenticated ingestion endpoint with idempotency, a unique-constraint race and input that reaches an `inet` column.

## Scope
Build:
- `SessionEventService.submit(SessionEventInput, idempotencyKey)` in the `customer` package, reusable by the simulator later.
- `POST /api/v1/session-events`, guarded by `hasAuthority('SIMULATOR_RUN')`, with a required `Idempotency-Key` header:
  - New key: store the event and return 201 with the `SessionEvent` body (`id`, `customerId`, `deviceId`, `eventType`, `ipAddress`, `occurredAt`).
  - Same key with equal fields: 200 with the stored event, unchanged, and no new row.
  - Same key with different fields: 422 (`IdempotencyKeyReusedException`).
  - Losing a unique-constraint race on the key: treat it as a replay and return the stored event, applying the same equal/different check.
- Validation (400 problem+json with an `errors` entry per field): missing required fields, `deviceFingerprint` longer than 64, `ipAddress` that is not IPv4, unknown `customerId` (400, not 404, because the contract has no 404 here).
- `occurredAt` defaults to server time when omitted; `ipAddress` is optional.
- Devices are looked up by fingerprint and created when unknown (`first_seen_at = occurredAt`, `os` null). Reuse the device registration from the `POST /transactions` path, and extract a shared `DeviceRegistry` if it isn't one already, so both paths behave the same.
- After commit (never on a replay or a rollback), publish a `SessionEventCommittedEvent` application event with event id, customer id, event type and occurredAt.
- Tests for acceptance criteria 1 to 4 in the issue, including the 403 path for a user without `SIMULATOR_RUN`, using `TestAuth` and stubbing the scoring-service.

Left out, as the issue says: scoring session events, Redis writes (the `ZADD` on `cust:{id}:auth` belongs to the Redis task that listens to the event) and the simulator.

## Why
The contract in `monedasegura-infra/docs/api/decision-api.yaml` (lines 153-182, 995-1013) defines the endpoint fully, and the schema (`V1__schema.sql`, `session_event` with a unique `idempotency_key`) and entity (`customer/SessionEvent.java`) are in place. `feature/PostgresRecentActivitySource.java` and `feature/ProfileFeatures.java` already count `session_event` rows for the ATO and device features, so this is one PR-sized ingestion path that follows the pattern set by #13.

Note for the spec writer: the local `develop` checkout is behind `origin/develop` and doesn't contain the #13 code yet. Read the transaction ingestion and any device registration code from the job's worktree (based on `origin/develop`).
