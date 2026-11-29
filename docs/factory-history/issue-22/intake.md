DECISION: ACCEPT
RISK: medium
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: `GET /customers` (masked picker) and `POST /simulator/runs` with the four scenarios NORMAL, CARD_FRAUD, ATO and ORIGINATION.
- The dependencies are merged: #13 (PR #37) added `DecisionPipeline` and `CustomerMasker`, and #16 (PR #38) added `SessionEventService`.
- The contract (`/simulator/runs`, `SimulationRequest`, `SimulationResult`, `/customers`, `Customer`) already exists in `monedasegura-infra`, so no docs change has to come first.
- Rated medium risk with a security surface: the work writes customers, devices, events and transactions, reads customer personal data (which must stay masked in responses and logs), and puts user search input into a query.

## Scope
Build what the issue specifies. All endpoints need `SIMULATOR_RUN`.

- **`GET /customers`**: a paged list of `Customer` items, masked with `CustomerMasker`, ordered by `home_city` and then id. The optional `q` matches the home city or the first word of the name, case-insensitively. It never matches the document or the masked parts of the name. Use the standard `PageParams`/`PageResponse` paging.
- **`POST /simulator/runs`** returns 201 with a `SimulationResult`: `scenario`, the masked `customer`, the `sessionEvents` it generated, and one `TransactionResult` per transaction, in order.
  - Validation: `customerId` is required except for ORIGINATION (400 if missing). An unknown customer gives 404. `count` is 1 to 50 and defaults to 1. Only NORMAL and CARD_FRAUD use it, and CARD_FRAUD always generates at least 3.
  - Every transaction goes through `DecisionPipeline.submit` with `source = SIMULATOR`, the requested `scenario` and a fresh UUID idempotency key. Every session event goes through `SessionEventService` with a fresh key. Events are submitted in time order, and no `occurredAt` is in the future.
  - Customer habits come from Postgres: the average non-BALANCE_QUERY amount over 90 days (default 150,000 COP), the top 3 categories (default `grocery_pos`), the most used counterparties, the home coordinates, and the most used device (a new device is registered if the customer has none).
  - The scenario rules are exactly as the issue describes them: amounts, spacing, the 01:00 Bogotá time for CARD_FRAUD with a duplicate second charge, ATO's 6 session events on a new device followed by 2 transfers from a city at least 300 km from home, ORIGINATION's new customer from fixed name and document lists, and the 8-city list.
  - The randomness comes from an injectable `java.util.random.RandomGenerator` bean, so tests can fix the seed.
- Customer personal data (full name, document) must never appear in responses or logs, only the masked forms.
- Tests: acceptance criteria 1 to 5 from the issue, including the 403 for an ANALYST, the 400 and 404 paths, and ATO still blocking by `ATO_FAILED_LOGINS` when scoring is down. `scenario` and `source` must never reach the scoring-service.

Left out, as the issue says: generating data in the app, scheduling simulations, generating DATASET_FRAUD data, and deleting simulated data.

## Why
The request matches `docs/data.md` §3 and the existing contract in `decision-api.yaml` (lines 571-624 and the schemas at 903 and 1202-1219). The `ATO_FAILED_LOGINS` rule that criterion 3 relies on is already seeded in `V2__seed_rbac_and_rules.sql`. The pieces it builds on were merged by #13 and #16, so this work is one new `simulator` package plus a customer query, and it fits in one pull request.

## Questions
