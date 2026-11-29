ESCALATE

## Summary
- Adds every `/rules` operation of `decision-api.yaml` except `/backtest`: list, create, detail, version, new version, PATCH a DRAFT, shadow, submit, approve and reject. The lifecycle follows `model.md` §6, and there is no migration and no new dependency.
- The round-1 security review blocked one bypass: a RISK_LEAD could PATCH another user's DRAFT and then approve it alone. Round 2 fixed it by making whoever edits a DRAFT its `created_by`.
- Final round 2: `GATE: PASS` with 135 tests and 0 failures. The code and security reviews are both `VERDICT: PASS` with no findings.
- I'm escalating because the change touches permissions and the two-step approval (separation of duties). This project requires a person to check that before merging.

## Why
Every acceptance criterion is met and tested, the gate and both reviews pass, and the change stays inside intake's Scope. Two things still stop an approval. First, this is permission-gated approval logic that changes what runs live, which is a must-check area in this project. Second, the round-2 fix changes what `created_by_id` means: it now holds the last editor of a DRAFT, not the original author. `model.md` §2/§6 and the contract don't say which one it should be, and a person should confirm that choice.

## Acceptance criteria
1. Create, shadow and submit: met. `createsShadowsSubmitsAndApprovesWithTwoPeople` checks the 201 DRAFT v1 with `createdBy`, then SHADOW, then a 409 that names the missing shadow results, then PENDING_APPROVAL once a hit and a backtest are seeded.
2. Two-step approval: met. The same test checks the creator's 403 problem+json (status unchanged), the ANALYST's 403, and the second RISK_LEAD's 200 ACTIVE with `approvedBy`/`approvedAt` set. After v2 is approved it checks v1 RETIRED, the order `[2,1]`, `activeVersion` = 2, and a SQL count of exactly one ACTIVE version. `RuleService.approve` checks 404, then 409, then 403 before any write, and retires the previous ACTIVE version in the same transaction under a `PESSIMISTIC_WRITE` lock on the rule row.
3. No restart needed: met. The cache is invalidated in `afterCommit`, and the test calls `RuleEvaluator` without calling `invalidate()` itself. It sees v1 live after the first approval and v2 instead of v1 after the second.
4. Errors: met. `rejectsAndReportsErrors` covers the reject reason and its clearing on resubmit, a blank reason (400), PATCH on an ACTIVE version (409), `condition.all[0].op` (400), `SCORE_BLOCK` (409), a lowercase code (400 `code`), an ANALYST's create (403), and the 404s.
5. Shadow statistics: met. I checked this one myself. The SQL ranks a BLOCK action 2 and the verdicts APPROVE 0, REVIEW 1, BLOCK 2. The seeded matched hits on APPROVE, REVIEW and BLOCK therefore give `verdictChanges` = 2, with `evaluated` = 4 and `matched` = 3, which the test asserts (lines 269-271). `RuleAction` has only REVIEW and BLOCK, so the `ELSE 1` case is correct. A DRAFT that never ran in shadow gets `shadowStats` null.
6. Docs: met. The `AGENTS.md` Endpoints bullet names `FieldValidationException`, and the Rules bullet names `rule.RuleService`, the row lock and the invalidation after commit.

## For the human
Recommendation: don't merge yet

This is ready to merge once you've done the checks below. The build is clean, but this project's rules say a person must check any change to permissions or two-step approval first.

1. **Confirm what `created_by_id` should mean after an edit.** Round 2 made `PATCH .../versions/{v}` overwrite `created_by_id` with the editor (`RuleService.update`, about line 128). This closes the self-approval bypass, but it has three side effects:
   - The original author is no longer recorded anywhere.
   - `createdAt` keeps the original time.
   - The rejection reason now reaches the last editor, not the person who created the version.

   `model.md` §7 says traceability "lives in the tables themselves", so decide whether this is acceptable. The alternative the security review offered: forbid a PATCH by anyone other than the creator (403), which keeps `created_by_id` as the true author. If you choose that, or want the meaning written down, update `monedasegura-infra/docs/model.md` first.
2. **Review the permission and approval code.** Check the `@PreAuthorize` on each endpoint against `x-required-permission`. Check the approve order (404, then 409, then 403 before any write) and that the previous ACTIVE version is retired under the rule-row lock. Note the accepted spec assumption that a creator may reject their own PENDING version.
3. **AGENTS.md managed block.** Both doc edits sit inside the `factory:start`/`factory:end` block, which `monedasegura-infra`'s `factory/bin/install` manages. Mirror them in the infra installer's copy, or a reinstall will drop them.
4. Minor and not blocking: `users.findById(callerId).orElseThrow()` returns a 500 if a token's user was deleted. This matches the existing call sites.

Files to look at:
- `src/main/java/com/monedasegura/decision/rule/RuleService.java`
- `src/main/java/com/monedasegura/decision/rule/RuleController.java`
- `src/main/java/com/monedasegura/decision/rule/RuleRepository.java`
- `src/test/java/com/monedasegura/decision/rule/RuleLifecycleTests.java`
- `AGENTS.md`
