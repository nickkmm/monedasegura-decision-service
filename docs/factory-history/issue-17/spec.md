# Case queue, case detail, take and resolve

> Issue #17: Add the case queue, case detail, take and resolve

## Summary
- Adds the four `/cases` operations from `decision-api.yaml` in package `cases`: queue, detail, take, resolve.
- The queue is one JPQL query with joins and database paging, sorted BLOCK first, then score descending with nulls last, then `openedAt` ascending.
- Take and resolve use conditional updates, so two concurrent takes give exactly one 200. Only the assignee can resolve, and labeling never touches the transaction or the decision.
- Customer data is masked through the existing `CustomerMasker`, and `scenario` follows the `DASHBOARD_READ` rule. Both reuse what `GET /transactions/{id}` already does.
- No schema change: `fraud_case` already exists in `V1__schema.sql`.

## Context
- **Contract**: `<main checkout>/../monedasegura-infra/docs/api/decision-api.yaml`, paths `/cases`, `/cases/{caseId}`, `/cases/{caseId}/take`, `/cases/{caseId}/resolve`, schemas `CaseSummary`, `CaseDetail`, `SessionEvent`, `PageMeta`, `UserRef`, `Customer`, `Transaction`, `Decision`. Rules are in `model.md` §7. `take` and `resolve` both return `CaseSummary`. `CaseSummary` has `id, status, label, verdict, score, degraded, amount, category, customer, assignedTo, openedAt, resolvedAt`. `CaseDetail` adds `notes, transaction, decision, recentTransactions, recentSessionEvents`.
- **Existing case code** (`src/main/java/com/monedasegura/decision/cases/`): the entity `FraudCase` (with `decision` OneToOne lazy, `assignedTo` ManyToOne `AppUser` lazy, `status`, `label`, `notes`, `openedAt`, `resolvedAt`), the enums `CaseStatus` and `CaseLabel`, and `FraudCaseRepository` (`findByDecisionId`). `decision.DecisionWriter` opens a case as `OPEN` and unassigned for every REVIEW/BLOCK decision. There is no controller or service yet.
- **Schema**: the `fraud_case` table is in `src/main/resources/db/migration/V1__schema.sql`. `transaction (customer_id, occurred_at)` and `session_event (customer_id, occurred_at)` already have indexes.
- **Decision mapping to reuse**: `decision.TransactionQueries.response(Decision)` (currently `private`) builds `DecisionResponse` with features and rule hits (via `DecisionRuleHitRepository.findWithRuleByDecisionId`) and `caseId`. `GET /transactions/{id}` uses it.
- **Transaction mapping and scenario rule**: `transaction.TransactionResponse.from(Transaction)` and `.withoutScenario()`. `transaction.TransactionController.canSeeScenario(Authentication)` (private) drops `scenario` unless the caller has `DASHBOARD_READ`. `TransactionIngestionTests.detailMasksTheCustomerAndShowsTheScenarioOnlyWithDashboardRead` shows how to test that, with a token issued straight from `JwtTokenIssuer` that holds only `CASE_READ`.
- **Masking**: `customer.CustomerMasker.mask(Customer)` gives `customer.CustomerResponse` (`id, maskedName, maskedDocument, homeCity, createdAt`).
- **Session events**: the entity `customer.SessionEvent` and `customer.SessionEventRepository` exist (only `findByIdempotencyKey`). There is no response record for the contract's `SessionEvent` yet.
- **Shared helpers**: `web.PageParams` (`@Valid`, `size` 1..100, so `size=101` gives 400), `web.PageResponse<T>(page, size, total, items)`, `web.NotFoundException`, `web.ConflictException`, `web.BusinessForbiddenException` (403 problem+json), `web.ApiExceptionHandler` (bean validation, unreadable JSON and type mismatch all give 400 problem+json), `rbac.CurrentUser.id()`, `rbac.UserRef.of(AppUser)`, `rbac.PermissionCode`.
- **Seeded permissions** (`V2__seed_rbac_and_rules.sql`): ANALYST and RISK_LEAD have `CASE_READ` and `CASE_RESOLVE`. AUDITOR and DATA_SCIENTIST have `CASE_READ` but not `CASE_RESOLVE`.
- **Tests**: `rbac.TestAuth` (`@Import(TestAuth.class)`, `createUser(RoleCode...)`), `TestcontainersConfiguration` (Postgres `postgres:16.6-alpine`), and `scoring.ScoringStub` if cases are created through `POST /transactions`.

## Requirements
1. Create `cases.CaseController`, plus a service such as `cases.CaseService` and the response records `cases.CaseSummaryResponse`, `cases.CaseDetailResponse` and `cases.ResolveCaseRequest`. Create `customer.SessionEventResponse` for the contract's `SessionEvent`. Field names and nullability must match the contract exactly: `score`, `label`, `assignedTo`, `resolvedAt` and `notes` are serialized as `null`, not omitted.
2. `GET /cases` with `@PreAuthorize("hasAuthority('CASE_READ')")`:
   - Query parameters: `status` as a comma-separated list of `CaseStatus` (absent means `OPEN,IN_REVIEW`), `verdict` (optional `Verdict`), `assignedToMe` (boolean, default `false`, filters on `assigned_to_id = CurrentUser.id()`), and `@Valid PageParams`.
   - An invalid enum value in `status` or `verdict` gives 400 problem+json.
   - Sort order: `verdict = BLOCK` first, then `decision.score DESC NULLS LAST`, then `openedAt ASC`, then `id` as the final tie-breaker so paging is stable.
   - One query with joins (fraud_case, decision, transaction, customer, and a left join to app_user for the assignee), paged in the database with `LIMIT/OFFSET` through `Pageable`, plus one count query. There must be no N+1 loading per item.
   - Returns `PageResponse<CaseSummaryResponse>`. `verdict`, `score` and `degraded` come from the case's decision. `amount` (a COP integer, `longValueExact()`) and `category` come from its transaction. `customer` is `CustomerMasker.mask(...)`. `assignedTo` is `UserRef.of(...)`, or null.
3. `GET /cases/{caseId}` with `CASE_READ` returns `CaseDetailResponse`:
   - all the summary fields, plus `notes`;
   - `transaction` built with `TransactionResponse.from`;
   - `decision` built with the same mapping as `GET /transactions/{id}`. Make `TransactionQueries.response(Decision)` (or a renamed public equivalent) public and call it. Do not duplicate it;
   - `recentTransactions`: the same customer's transactions with `occurred_at` strictly before this transaction's `occurred_at`, newest first, at most 10. The case's own transaction is never in the list;
   - `recentSessionEvents`: the same customer's session events with `occurred_at` in `[tx.occurredAt − 24 h, tx.occurredAt)`, newest first;
   - an unknown id gives 404 problem+json via `NotFoundException`.
4. Add derived or `@Query` methods to `TransactionRepository` and `SessionEventRepository` for the two lists in requirement 3. Do not filter in memory.
5. `scenario` on `transaction` and on every item of `recentTransactions` is present only for callers with `DASHBOARD_READ`, using `TransactionResponse.withoutScenario()`. Share the existing check from `TransactionController` (for example by moving it to a small public helper) instead of copying it.
6. `POST /cases/{caseId}/take` with `@PreAuthorize("hasAuthority('CASE_RESOLVE')")`:
   - One conditional update (`UPDATE ... SET status = IN_REVIEW, assigned_to_id = :me WHERE id = :id AND status = OPEN`) that returns the affected row count.
   - When the count is 0: 404 if the case does not exist, otherwise 409 via `ConflictException`.
   - On success, returns 200 with the `CaseSummaryResponse` as re-read after the update (`status = IN_REVIEW`, `assignedTo` = caller).
7. `POST /cases/{caseId}/resolve` with `CASE_RESOLVE` and body `ResolveCaseRequest { @NotNull CaseLabel label; @Size(max = 2000) String notes }` with `@Valid`:
   - Unknown id gives 404.
   - Status not `IN_REVIEW` gives 409.
   - `IN_REVIEW` but `assigned_to_id` is not the caller gives 403 problem+json via `BusinessForbiddenException`.
   - A missing or invalid label, or notes over 2000 characters, gives 400.
   - Use a conditional update (`WHERE id = :id AND status = IN_REVIEW AND assigned_to_id = :me`) that sets `label`, `notes`, `status = RESOLVED` and `resolved_at = now`. Returns 200 with the updated `CaseSummaryResponse`.
   - It must not modify the `transaction` or `decision` rows.
8. Never log the customer's full name or document number in clear. The `cases` code logs no customer personal data at all.
9. Add tests (Testcontainers, scoring-service stubbed or not called) covering every acceptance criterion below, in `src/test/java/com/monedasegura/decision/cases/`. Tests that assert the whole queue must isolate themselves from cases created by other test classes in the same database, for example by deleting `fraud_case` rows in `@BeforeEach` or by asserting only on the ids they created.
10. In `AGENTS.md`, under "This repo", add one bullet for cases: state changes go through conditional updates in `cases`, responses mask the customer with `CustomerMasker`, and the decision mapping is `TransactionQueries`'.

## Acceptance criteria
1. `CaseQueueTests`, ordering: given cases for BLOCK 0.92, REVIEW 0.71, REVIEW degraded (score null) and BLOCK 0.97, `GET /cases` as an ANALYST returns them in the order BLOCK 0.97, BLOCK 0.92, REVIEW 0.71, REVIEW null. The degraded item has `"score": null` and `"degraded": true`. Verify with `./mvnw -B verify -Dtest=CaseQueueTests`.
2. `CaseQueueTests`, filters and paging: `verdict=BLOCK` returns only the two BLOCK cases. `assignedToMe=true` returns only cases assigned to the caller. `status=RESOLVED` returns only resolved cases. `page=1&size=2` over four cases returns 2 items with `page=1`, `size=2`, `total=4`. `size=101` gives 400 problem+json. `verdict=FOO` gives 400.
3. Every `CaseSummary` in the queue response has `customer.maskedName` and `customer.maskedDocument` (for example `****4821`). The raw response body does not contain the customer's full name or full document number. `assignedTo` is `{id, fullName}` or `null`.
4. Take: on an OPEN case, an ANALYST gets 200 with `status = IN_REVIEW` and `assignedTo.id` = the caller. Taking it again (same or another analyst) gives 409 problem+json. An unknown id gives 404. Two takes of the same OPEN case run concurrently from two threads by two analysts yield exactly one 200 and one 409, and the stored `assigned_to_id` is the winner's.
5. Resolve: the assignee resolving with `{"label":"CONFIRMED_FRAUD","notes":"..."}` gets 200 with `status = RESOLVED`, `label = CONFIRMED_FRAUD` and a non-null `resolvedAt`. Another analyst resolving an IN_REVIEW case gets 403 problem+json. Resolving an OPEN case gives 409. `{"label":"MAYBE"}`, `{}`, or notes of 2001 characters give 400. After resolving, the case is absent from the default `GET /cases` and present with `status=RESOLVED`. The case's transaction and decision rows (verdict, score, features) are unchanged.
6. Detail: `GET /cases/{id}` returns `decision` with `features` and `ruleHits` equal to what `GET /transactions/{transactionId}` returns for the same decision. Given 12 earlier transactions of the customer plus one later one, `recentTransactions` has exactly 10 items, all strictly earlier, newest first. Given session events at −1 h, −23 h, −25 h and +1 h relative to the transaction, `recentSessionEvents` contains only −1 h and −23 h, in that order. An unknown id gives 404.
7. Scenario: `GET /cases/{id}` with a token holding `CASE_READ` and `DASHBOARD_READ` includes `transaction.scenario`. With a token holding only `CASE_READ`, neither `transaction` nor any `recentTransactions` item has a `scenario` key.
8. RBAC: an AUDITOR gets 200 on `GET /cases` and `GET /cases/{id}`, and 403 problem+json on `POST /cases/{id}/take` and `POST /cases/{id}/resolve`. No token gives 401.
9. `grep -rn "getFullName\|getDocumentNumber" src/main/java/com/monedasegura/decision/cases` finds no use inside a log statement, and no class under `cases` logs a `Customer` or `CustomerResponse`.
10. `AGENTS.md` contains the new cases bullet described in requirement 10.

## Out of scope
- Automatic assignment, reopening or unassigning a case, releasing or reprocessing a transaction, notifications (the issue's out of scope).
- Any change to `transaction` or `decision` rows on resolve, and any Kafka event for case changes.
- New Flyway migrations or indexes. `V1`/`V2` are never edited.
- Editing `monedasegura-infra` docs, or adding filters or sort options that are not in the contract.
- Changing the `GET /transactions/{id}` response shape (only the visibility of the shared mapping and of the scenario helper changes).
- Any change to `factory/checks.sh` or `factory/config.json`.

## Assumptions
- A final `id` tie-breaker is added to the sort. Reason: it makes database paging deterministic without changing the order the contract specifies.
- The 24 h window is `[occurredAt − 24 h, occurredAt)`, and "before this one" compares `occurred_at`. Reason: it matches "in the 24 h before the transaction" and keeps the case's own transaction out of the list.
- When a resolve fails, the 409 status check comes before the 403 assignee check. Reason: the issue lists "only `IN_REVIEW` (else 409)" first, and a case that is not IN_REVIEW has no meaningful assignee to compare.
- `SessionEvent.ipAddress` is omitted when null, as `TransactionResponse` does for optional fields. Reason: the contract does not mark it required or nullable.
- The case detail's `decision` is the case's own decision (the one `fraud_case.decision_id` references), not later re-evaluations. Reason: `CaseDetail.decision` is a single object tied to the case.
