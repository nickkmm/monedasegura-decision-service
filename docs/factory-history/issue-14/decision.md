ESCALATE

## Summary
- Round 3 followed feedback-1. It merged `origin/develop` (#36, #37) without a rebase, resolved the `UserRef.java` and `AGENTS.md` conflicts as asked, and added `RuleActivationEndToEndTests`. That test shows a newly approved version is applied by `POST /transactions` with no restart.
- The rules API is unchanged since round 2: every `/rules` operation except `/backtest`, the `model.md` §6 lifecycle, two-step approval enforced in code, and a rule-row lock with cache invalidation after commit.
- Final round 3: `GATE: PASS` (172 tests, 0 failures). The code and security reviews are both `VERDICT: PASS` with no findings.
- I'm escalating because this touches permissions and two-step approval. This project requires a person to check that. The open question from round 2 about what `created_by_id` means after a PATCH is still open.

## Why
Every acceptance criterion is met and tested, the gate and both reviews pass, and the change stays inside intake's Scope plus the end-to-end test that the feedback asked for. The change is permission-gated approval logic that changes live decision behaviour, and the project rules say a person must check that before merging. The PATCH-makes-editor-the-author choice also changes what `created_by_id` means, and `model.md` doesn't settle it.

## Acceptance criteria
1. Create, shadow and submit: met. `RuleLifecycleTests.createsShadowsSubmitsAndApprovesWithTwoPeople` checks the 201 v1 DRAFT with `createdBy`, then SHADOW, then a 409 naming the missing shadow results, then PENDING_APPROVAL once a hit and a backtest are seeded.
2. Two-step approval: met. The same test checks the creator's 403 problem+json (status unchanged), the ANALYST's 403, and the second RISK_LEAD's ACTIVE with `approvedBy`/`approvedAt`. After v2 is approved it checks v1 RETIRED, the order `[2,1]`, and a SQL count of exactly one ACTIVE version. I checked `RuleService.approve` (lines 172-186) myself. Under the rule-row lock it runs 404, then 409, then 403 before any write, and it retires the previous ACTIVE version in the same transaction.
3. No restart needed: met. `RuleEvaluator` sees the new version without a test-side `invalidate()`. Since round 3, `RuleActivationEndToEndTests` also shows the next `POST /transactions` gives REVIEW with a `shadow = false` hit after approval.
4. Errors: met. `rejectsAndReportsErrors` covers the reject reason and its clearing on resubmit, a blank reason (400), PATCH on an ACTIVE version (409), `condition.all[0].op` (400), `SCORE_BLOCK` (409), a lowercase code (400 `code`), an ANALYST's create (403), and the 404s.
5. Shadow statistics: met. `computesShadowStatistics` asserts evaluated 4, matched 3, verdictChanges 2, `since` = the earliest `decided_at`, and `backtest` null. A never-shadowed DRAFT gets `shadowStats` null.
6. Docs: met. The `AGENTS.md` diff names `FieldValidationException` in Endpoints and `rule.RuleService` with the lock and the after-commit invalidation in Rules. Develop's Models and Decisions bullets are kept.

I also checked every `@PreAuthorize` in `RuleController` against the contract's `x-required-permission` (`decision-api.yaml` lines 290-475). All ten match.

## For the human
Recommendation: don't merge yet

This is ready to merge once you've done the checks below. The build and reviews are clean, but this project's rules require a person to check any change to permissions or two-step approval.

1. **Decide what `created_by_id` means after an edit.** `RuleService.update` (line 128) overwrites `created_by_id` with whoever PATCHes a DRAFT. This closes the self-approval bypass, but it has side effects:
   - The original author is lost.
   - `createdAt` keeps the original time.
   - The rejection now goes to the last editor.

   The alternative is to forbid a PATCH by anyone other than the creator (403). If you prefer that, or want the meaning written down, update `monedasegura-infra/docs/model.md` first.
2. **Review the approval and permission code.**
   - The approve order and the retire step under the lock in `RuleService.approve`.
   - The accepted spec assumption that a creator may reject their own PENDING version.
3. **Check the merge resolution.**
   - `rbac/UserRef.of` is now null-safe. Develop's caller `model.ModelRegistry` already checks for null, so it behaves the same.
   - `AGENTS.md` keeps the bullets from both sides.
4. **AGENTS.md managed block.** Both doc edits are inside `factory:start`/`factory:end`, which `monedasegura-infra`'s `factory/bin/install` manages. Mirror them there, or a reinstall drops them.
5. Minor: `users.findById(callerId).orElseThrow()` gives a 500 if a token's user was deleted. This matches the existing call sites.

Files to look at:
- `src/main/java/com/monedasegura/decision/rule/RuleService.java`
- `src/main/java/com/monedasegura/decision/rule/RuleController.java`
- `src/main/java/com/monedasegura/decision/rule/RuleRepository.java`
- `src/main/java/com/monedasegura/decision/rbac/UserRef.java`
- `src/test/java/com/monedasegura/decision/rule/RuleLifecycleTests.java`
- `src/test/java/com/monedasegura/decision/rule/RuleActivationEndToEndTests.java`
- `AGENTS.md`
