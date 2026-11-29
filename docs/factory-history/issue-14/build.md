STATUS: READY

# Build: Rules API with versioning, shadow mode and two-step approval

## Summary
- Adds every `rules` operation except `/backtest` (`rule.RuleController` + transactional `rule.RuleService`), each guarded by its `x-required-permission`.
- Implements the §6 lifecycle: submit requires shadow hits and a backtest; approve runs 404 → 409 → 403 (self-approval) before any write and retires the previous ACTIVE version in the same transaction.
- Every change locks the rule row (`PESSIMISTIC_WRITE`) and invalidates `ActiveRuleCache` in `afterCommit`, so approvals take effect without a restart. Condition errors use the new `web.FieldValidationException`.
- Round 2: `PATCH` now makes the editor the version's author (`created_by_id`), so whoever wrote a condition can never approve it alone.
- `RuleLifecycleTests` (4 tests) covers AC 1-5 and the round-2 fix. `./mvnw -B verify` passes: 135 tests.

## Changes
- `web/FieldValidationException.java` (new): a 400 that carries `Item(field, message)` entries.
- `web/ApiExceptionHandler.java`: handles `FieldValidationException` as a 400 problem+json with the same `errors` array as bean validation.
- `rbac/UserRef.java` (new): `{id, fullName}` record with `of(AppUser)`. Returns null for a null user.
- `rule/RuleInput.java`, `RuleVersionInput.java`, `RejectRequest.java` (new): request bodies with bean validation. `condition` is bound as a raw `Object`.
- `rule/RuleVersionResponse.java`, `RuleSummaryResponse.java`, `RuleDetailResponse.java`, `ShadowStats.java` (new): the contract's response shapes. Null fields are serialized as `null`.
- `rule/RuleRepository.java`: adds `existsByCode`, `findAllByOrderByCodeAsc`, and `findForUpdate` with `@Lock(PESSIMISTIC_WRITE)`.
- `rule/RuleVersionRepository.java`: adds fetch-joined queries (`findAllWithUsers`, `findWithUsersByRuleId`, `findWithUsersByRuleIdAndVersion`, all newest first), `maxVersion` and `findByRuleIdAndStatus`.
- `rule/RuleService.java` (new):
  - It runs the lifecycle under the rule-row lock and registers `ActiveRuleCache.invalidate()` as an `afterCommit` synchronization on every write.
  - `update` (PATCH) sets `created_by_id` to the caller, so the self-approval check in `approve` compares against whoever last wrote the content (round 2). The controller passes `CurrentUser.id()`.
  - Duplicate codes become a 409: through a pre-check, and through `DataIntegrityViolationException` on `saveAndFlush`.
  - `shadowStats` comes from one grouped `decision_rule_hit JOIN decision JOIN rule_version` query with `FILTER` counts and a severity CASE. A SHADOW version with no hits gets `since = createdAt` and zero counts.
- `rule/RuleController.java` (new): the ten endpoints, each with its `@PreAuthorize("hasAuthority(...)")`.
- `src/test/java/.../rule/RuleLifecycleTests.java` (new):
  - MockMvc + Testcontainers + `TestAuth`.
  - Customers, transactions, decisions and shadow hits are seeded with SQL, and `backtest_json` is set with SQL.
  - `@AfterEach` deletes every committed row and calls `cache.invalidate()`.
  - Round 2: `theEditorOfADraftBecomesItsAuthorAndCannotApproveIt`. User B creates a version and user A patches it, which makes A its author. A shadows and submits it, and A's approve returns 403 with the status unchanged. B's approve then returns 200 ACTIVE.
- `AGENTS.md`:
  - The Endpoints bullet now names `FieldValidationException`.
  - The Rules bullet now says that lifecycle changes go through `rule.RuleService`, which locks the rule row and invalidates the cache after commit.
  - Both edits are inside the `factory:start`/`factory:end` block, which is marked "managed by monedasegura-infra factory/bin/install". Earlier jobs (for example 49c99a8) edited the same bullets, and the spec asks for these edits, so I made them here. The same lines may need to be mirrored in the infra installer's copy.

## Acceptance criteria
1. [x] **Create, shadow and submit.** `RuleLifecycleTests.createsShadowsSubmitsAndApprovesWithTwoPeople` checks each step:
   - A RISK_LEAD `POST /rules` with `NIGHT_TRANSFER` returns 201. The detail has one version: v1, DRAFT, `createdBy.id` = that user.
   - `/shadow` returns 200 SHADOW.
   - `/submit` with no hits returns 409, and its detail contains "shadow results".
   - After a seeded shadow hit and a SQL `backtest_json`, `/submit` returns 200 PENDING_APPROVAL.
2. [x] **Two-step approval** (same test):
   - The creator's approve returns 403 problem+json (content type and `status` 403 checked), and the DB status stays PENDING_APPROVAL.
   - An ANALYST's approve returns 403.
   - A second RISK_LEAD's approve returns 200 ACTIVE, with `approvedBy.id` = that user and `approvedAt` non-null.
   - v2 is created (201, version 2, DRAFT), shadowed, seeded, submitted and approved.
   - `GET /rules/{id}` then shows versions `[2, 1]`, v2 ACTIVE, v1 RETIRED with its `approvedBy` unchanged, and `activeVersion.version` = 2.
   - The SQL count of ACTIVE versions for the rule is 1.
3. [x] **No restart needed** (same test, with no `invalidate()` call from the test):
   - After v1's approval, `RuleEvaluator.evaluate(vector(is_night=true), 0.1)` returns a matched hit for v1 with `shadow=false`, and the verdict is BLOCK.
   - After v2's approval, the hits contain v2 and not v1.
4. [x] **Errors.** `RuleLifecycleTests.rejectsAndReportsErrors` checks each case:
   - Reject with "Too broad" returns 200 DRAFT with that `rejectionReason`.
   - Shadow and submit again return `rejectionReason` null.
   - A blank reason returns 400 with field `reason`.
   - PATCH on an ACTIVE version returns 409.
   - The `>` op on `is_night` returns 400 with field `condition.all[0].op`.
   - `SCORE_BLOCK` returns 409.
   - A lowercase code returns 400 with field `code`.
   - An ANALYST's create returns 403.
   - A random rule UUID returns 404, and an unknown version returns 404.
5. [x] **Shadow statistics.** `RuleLifecycleTests.computesShadowStatistics`:
   - A BLOCK SHADOW version gets four hits: unmatched/APPROVE, matched/APPROVE, matched/REVIEW and matched/BLOCK. `GET .../versions/1` then returns `evaluated` 4, `matched` 3, `verdictChanges` 2, `since` = the earliest `decided_at`, and `backtest` null.
   - A new DRAFT v2 has `shadowStats` null, both in the 201 response and in a GET.
6. [x] **Docs.** The `AGENTS.md` diff shows the Endpoints bullet naming `FieldValidationException`, and the Rules bullet naming `rule.RuleService`, the rule-row lock and the invalidation after commit.

## Validation
- Round 2: `bash <main checkout>/factory/checks.sh` from the worktree: exit 0, BUILD SUCCESS, 135 tests, 0 failures (`RuleLifecycleTests`: 4 tests, 0 failures).
- `./mvnw -B -q verify -Dtest=RuleLifecycleTests -Dsurefire.failIfNoSpecifiedTests=false`: passed, 3 tests and 0 failures.
- `bash <main checkout>/factory/checks.sh` from the worktree: exit 0, BUILD SUCCESS, 134 tests, 0 failures and 0 errors.
- `git status --porcelain`: empty after the commits.

## Log
### Round 1
- Checked the branch (`factory/008-add-the-rules-api`) and read the spec, the contract's `/rules` paths and schemas, and model.md §6.
- No setup was needed beyond the Maven wrapper.
- Implemented the exception, `UserRef`, DTOs, repositories, service, controller and tests. All tests passed on the first full run.
- Updated AGENTS.md.
- Committed in three commits, pushed, and opened draft PR #35 (https://github.com/nickkmm/monedasegura-decision-service/pull/35).
- This is an API-only task, so no dev server or browser check was needed.

### Round 2
- The gate passed in round 1. The code review gave PASS with no findings.
- Security review finding 1 (CHANGES): PATCH let a RULE_WRITE user rewrite another user's DRAFT while `created_by_id` kept the old author, so they could then approve their own condition.
  - Fixed: `RuleService.update` now sets `created_by_id` to the caller, which is the review's first suggested fix. The controller passes `CurrentUser.id()`.
  - Added the test `theEditorOfADraftBecomesItsAuthorAndCannotApproveIt`: user B creates, A patches, and A's approve returns 403.
- Security notes (optional, unchanged): `findById(...).orElseThrow()` for a deleted token user would give a 500. This is a robustness point only and outside the spec.
- Commit 7a1aa34 is pushed. Draft PR #35 updates itself.
