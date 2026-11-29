ESCALATE

## Summary
- The branch adds the four `/cases` operations (queue, detail, take, resolve) in package `cases`, as `decision-api.yaml` specifies.
- Round 1 gate: `GATE: PASS` (197 tests, 0 failures). The code review and the security review both say `VERDICT: PASS` with no findings.
- Every spec acceptance criterion is met. I checked the contract schemas, the permissions and the concurrent-take test myself.
- There is no migration, dependency, config, CI or env change, and nothing differs from the contract.
- It still waits for a person: it adds permission checks and an assignee-only access rule, and this project's rules say a person must check anything that touches permissions.

## Why
The change is complete, inside intake's Scope, and backed by convincing tests and a green gate. It adds `CASE_READ` and `CASE_RESOLVE` authorization on four new endpoints, plus an "only the assignee can resolve" rule. That touches access and permissions, so a person has to look at it before it merges.

## Acceptance criteria
1. Ordering (BLOCK 0.97, BLOCK 0.92, REVIEW 0.71, REVIEW null): met. `findQueue` orders by a BLOCK-first CASE expression, then `d.score DESC NULLS LAST`, `openedAt ASC` and `id ASC`. `CaseQueueTests.queueIsOrderedByVerdictThenScoreWithUnscoredLast` asserts this order, and the null score with `degraded: true`.
2. Filters and paging: met. There are tests for verdict, assignedToMe, status (default and comma list), `page=1&size=2` with `total=4`, and 400 for `size=101`, `verdict=FOO`, `status=OPEN,FOO` and `page=-1`. Paging happens in the database (one select plus one count, per the show-sql run in build.md).
3. Masking: met. `CaseSummaryResponse.from` uses only `CustomerMasker.mask`. The test checks that the raw body contains neither the full name nor the document. `assignedTo` is a `UserRef` or null.
4. Take: met. A native conditional `UPDATE ... WHERE id = :id AND status = 'OPEN'` does the take. When it changes 0 rows, the service gives 404 if the case doesn't exist and 409 otherwise. I read `concurrentTakesHaveExactlyOneWinner`: two threads start on one latch, the test asserts one 200 and one 409, and the stored `assigned_to_id` is the winner's.
5. Resolve: met. A conditional update on `status = IN_REVIEW AND assignedTo.id = :me` does the resolve. When it changes nothing, the service gives 404, then 409, then 403 (`BusinessForbiddenException`). The bad bodies give 400. The test compares the transaction and decision rows before and after and finds them unchanged.
6. Detail: met. `TransactionQueries.response` is now public and reused, not copied, and the test checks it equals `GET /transactions/{id}` `decisions[0]`. The recent lists come from repository queries (`findTop10...Before...OrderByOccurredAtDesc`, and `findInWindow` over `[t-24h, t)`), and tests cover the edges of the window.
7. Scenario: met. A shared `ScenarioAccess.canSee` replaces the private copy. `CaseDetailResponse.withoutScenario` strips `scenario` from the transaction and from every recent transaction, and a test covers it.
8. RBAC: met. Each `@PreAuthorize` matches the operation's `x-required-permission` in the contract. Tests give an AUDITOR 200 on reads and 403 on take and resolve, and 401 to callers without a token.
9. No customer personal data in logs: met. The diff adds no logger and no `getFullName` or `getDocumentNumber` calls under `cases`.
10. AGENTS.md bullet: met (one line added).

## For the human
Recommendation: don't merge yet

This is a clean, complete PR. The only thing holding it back is the project rule that a person must check any change that touches permissions. To clear it, check these points (about 10 minutes):

1. **Authorization on the new endpoints.** In `src/main/java/com/monedasegura/decision/cases/CaseController.java`, check that `GET /cases` and `GET /cases/{caseId}` require `CASE_READ`, that take and resolve require `CASE_RESOLVE`, and that the caller's id comes from `CurrentUser.id()`.
2. **Assignee-only resolve and the concurrent take.** These are the `take` and `resolve` queries in `src/main/java/com/monedasegura/decision/cases/FraudCaseRepository.java`, and the order of the 404, 409 and 403 checks in `CaseService.resolve`. The tests are in `src/test/java/com/monedasegura/decision/cases/CaseLifecycleTests.java`.
3. **The scenario helper move.** `src/main/java/com/monedasegura/decision/transaction/ScenarioAccess.java` replaces the private check in `TransactionController`. Confirm the behavior of `GET /transactions/{id}` and `POST /transactions` is unchanged. `TransactionIngestionTests` still pass.
4. **Product and privacy question (outside this PR).** The security reviewer pointed out that `recentSessionEvents` returns `ipAddress` in clear to every `CASE_READ` holder, including AUDITOR and DATA_SCIENTIST. That is what the contract defines, so the PR is correct as it stands. If IP addresses should be masked like the name and document, change `monedasegura-infra/docs/api/decision-api.yaml` first, in a separate change.

If those look right, merge.
