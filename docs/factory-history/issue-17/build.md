STATUS: READY

# Build: Case queue, case detail, take and resolve

## Summary
- Adds the four `/cases` operations (queue, detail, take, resolve) in package `cases`, matching `decision-api.yaml`.
- The queue is one fetch-join JPQL query, paged in the database (`offset ? rows fetch first ? rows only`), plus one count query. It is sorted BLOCK first, then score DESC NULLS LAST, then `openedAt`, then `id`.
- Take and resolve are conditional updates, so concurrent takes give exactly one 200. Resolve never touches the transaction or decision rows.
- The detail reuses `TransactionQueries.response` (now public). The scenario check moved to the shared `transaction.ScenarioAccess`, and the customer is always masked through `CustomerMasker`.
- 25 new tests in `src/test/java/com/monedasegura/decision/cases/`. The full gate is green (197 tests). Draft PR #39.

## Changes
- `transaction/ScenarioAccess.java` (new): the public `canSee(Authentication)` `DASHBOARD_READ` check, moved out of `TransactionController`.
- `transaction/TransactionController.java`: uses `ScenarioAccess.canSee`. The private copy and its unused imports are removed.
- `decision/TransactionQueries.java`: `response(Decision)` is now public, with a javadoc. It is otherwise unchanged.
- `transaction/TransactionRepository.java`: `findTop10ByCustomerIdAndOccurredAtBeforeOrderByOccurredAtDesc`.
- `customer/SessionEventRepository.java`: `findInWindow(customerId, from, to)` gives `[from, to)`, newest first.
- `customer/SessionEventResponse.java` (new): the contract's `SessionEvent`. `ipAddress` is omitted when null.
- `cases/FraudCaseRepository.java`: adds four queries:
  - `findQueue`: fetch joins, `IN :statuses`, `IN :verdicts`, `(:mine = false OR a.id = :me)`, the contract's order plus an `id` tie-breaker, and an explicit `countQuery`.
  - `findWithDetailsById`
  - `take`: a native `UPDATE ... WHERE id AND status = 'OPEN'`.
  - `resolve`: a JPQL `UPDATE ... WHERE id AND status = IN_REVIEW AND assignedTo.id = :me`.
- `cases/CaseSummaryResponse.java`, `cases/CaseDetailResponse.java`, `cases/ResolveCaseRequest.java` (new): the contract records. `label`, `score`, `assignedTo`, `resolvedAt` and `notes` are serialized as null. `category` is omitted when null, like `TransactionResponse`.
- `cases/CaseService.java` (new):
  - queue and detail run in read-only transactions.
  - take and resolve run the conditional update. When it matches 0 rows, the service returns 404 (unknown case), 409 (wrong status) or 403 (`BusinessForbiddenException`, not the assignee), in that order. On success it re-reads the case.
- `cases/CaseController.java` (new): the endpoints, each with `@PreAuthorize` `CASE_READ` / `CASE_RESOLVE`.
  - `status` is a comma-separated `List<CaseStatus>` and defaults to OPEN,IN_REVIEW. `verdict`, `assignedToMe` and `@Valid PageParams` are the other parameters.
  - The detail drops `scenario` through `CaseDetailResponse.withoutScenario()`.
- Tests: `CaseFixtures` (JDBC inserts, so no scoring call), `CaseQueueTests`, `CaseLifecycleTests`, `CaseDetailTests`.
- `AGENTS.md`: a new **Cases** bullet under "This repo".

## Acceptance criteria
1. [x] Ordering: `CaseQueueTests.queueIsOrderedByVerdictThenScoreWithUnscoredLast` asserts the order BLOCK 0.97, BLOCK 0.92, REVIEW 0.71, REVIEW null. The degraded item has `score` present and null, and `degraded: true`. `./mvnw -B verify -Dtest='Case*Tests'` gave 25 tests, 0 failures.
2. [x] Filters and paging:
   - `verdictFilterReturnsOnlyThatVerdict`: the two BLOCK cases, `total=2`.
   - `assignedToMeReturnsOnlyTheCallersCases`: only the caller's case.
   - `statusFilterAndDefaultStatuses`: `status=RESOLVED` gives only the resolved case, the default excludes it, and the comma list works.
   - `pagesAreCutInTheDatabase`: `page=1&size=2` gives 2 items, `page=1`, `size=2`, `total=4`.
   - `invalidParametersAre400`: `size=101`, `verdict=FOO`, `status=OPEN,FOO` and `page=-1` all give 400 problem+json.
   - With `-Dspring.jpa.show-sql=true` the queue issues one select with all joins, ending `offset ? rows fetch first ? rows only`, plus one `count` select. There are no per-item selects.
3. [x] Masking: `customerIsMaskedInEveryItem` asserts each item's `customer.maskedName` is "María F*** G***" and its `maskedDocument` is "****4821", with only the five Customer keys. The raw body contains neither the full name, nor the document, nor `documentNumber`. `assignedTo` is null when unassigned and `{id, fullName}` when assigned (`assignedToMeReturnsOnlyTheCallersCases`).
4. [x] Take:
   - `takeAssignsAnOpenCaseToTheCaller`: 200, IN_REVIEW, `assignedTo.id` = caller, and the DB row matches.
   - `takingATakenCaseAgainIs409`: the same analyst and another analyst both get 409 problem+json.
   - `takingAnUnknownCaseIs404`: 404.
   - `concurrentTakesHaveExactlyOneWinner`: two threads with a start latch give exactly one 200 and one 409, and the stored `assigned_to_id` is the winner's.
5. [x] Resolve:
   - `theAssigneeResolvesWithoutTouchingTheTransactionOrDecision`: 200, RESOLVED, CONFIRMED_FRAUD, non-null `resolvedAt`, and the notes are stored. The full `transaction` and `decision` rows are equal before and after. The case is absent from the default queue and present with `status=RESOLVED`.
   - `anotherAnalystCannotResolve`: 403 problem+json.
   - `resolvingAnOpenOrResolvedCaseIs409`: 409.
   - `invalidResolveBodiesAre400`: `{"label":"MAYBE"}`, `{}`, 2001-character notes and invalid JSON all give 400 problem+json.
   - `resolvingAnUnknownCaseIs404`: 404.
6. [x] Detail:
   - `detailCarriesTheSummaryTransactionAndTheSameDecisionAsTheTransactionDetail`: the `decision` node equals `GET /transactions/{id}` `decisions[0]` (features, ruleHits and caseId included).
   - `recentTransactionsAreTheLastTenEarlierOnesNewestFirst`: given 12 earlier transactions and 1 later one, the list is exactly the 10 newest earlier ones, in order.
   - `recentSessionEventsAreTheOnesInThe24HoursBefore`: of events at −25 h, −1 h, +1 h and −23 h, only −1 h and −23 h come back, in that order.
   - `detailOfAnUnknownCaseIs404`: 404.
7. [x] Scenario: `scenarioIsShownOnlyWithDashboardRead`. A token with CASE_READ and DASHBOARD_READ includes `transaction.scenario` and `recentTransactions[0].scenario`. A token with only CASE_READ gets neither key.
8. [x] RBAC: `auditorReadsButCannotTakeOrResolve` gives an AUDITOR 200 on the list and the detail, and 403 problem+json on take and resolve. `withoutATokenEveryOperationIs401` gives 401 on all four operations. `detailWithoutCaseReadIs403` covers a caller without CASE_READ.
9. [x] `grep -rn "getFullName\|getDocumentNumber" src/main/java/com/monedasegura/decision/cases` and `grep -rn "log\.\|Logger" src/main/java/com/monedasegura/decision/cases` both print nothing: the `cases` code logs nothing.
10. [x] `AGENTS.md` has the new **Cases** bullet. It covers the conditional updates in `cases`, `CustomerMasker`, the decision mapping from `TransactionQueries.response`, and `ScenarioAccess`.

## Validation
- `./mvnw -B -q compile`: passed.
- `./mvnw -B verify -Dtest='Case*Tests' -Dsurefire.failIfNoSpecifiedTests=false`: passed, 25 tests.
- `./mvnw -B test -Dtest='CaseQueueTests#pagesAreCutInTheDatabase' -Dspring.jpa.show-sql=true`: passed. One paged select plus one count, no N+1.
- `bash <main checkout>/factory/checks.sh` from the worktree: passed, exit 0, BUILD SUCCESS, 197 tests, 0 failures.
- The two greps for AC 9 found nothing.

## Log
### Round 1
- Implemented spec.md: shared the decision mapping and the scenario check, added the recent-activity repository queries, then the case endpoints with their tests, then the AGENTS.md bullet. That is four commits.
- Every case test seeds its data straight through JDBC (`CaseFixtures`), so the scoring-service is never called. `CaseQueueTests` deletes `fraud_case` rows in `@BeforeEach` to isolate its whole-queue assertions. The other case test classes assert only on ids they created.
- Pushed `factory/012-add-the-case-queue` and opened draft PR #39 against `develop`.
