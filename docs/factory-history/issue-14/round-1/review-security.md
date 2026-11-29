VERDICT: CHANGES

## Summary
- Adds the ten `/rules` endpoints, each guarded by `hasAuthority` with the contract's `x-required-permission`. No checks by role.
- Self-approval is rejected with a 403 before any write, and the approval runs under a lock on the rule row. Shadow-stats SQL uses bound parameters, and nothing secret is committed or logged.
- Blocking: `PATCH` lets anyone with RULE_WRITE rewrite another user's DRAFT while `created_by_id` keeps the old author. A RISK_LEAD can then approve the condition they wrote, which bypasses the two-step rule.

## Findings
1. `src/main/java/com/monedasegura/decision/rule/RuleService.java:122-130` (`update`): the PATCH replaces `condition_json` and `action` of any DRAFT, but `created_by_id` stays the original author. The two-step check in `approve` (line 173) and the DB CHECK compare the approver only with `created_by_id`.
   - **How the bypass works:** RISK_LEAD A finds any DRAFT created by user B. That includes a version that was rejected back to DRAFT. A patches it with any condition and action (for example a broad BLOCK rule). A then calls shadow and submit (both need only RULE_WRITE), waits for one shadow hit, and approves it alone. The check passes because A is not `created_by_id`.
   - **Impact:** one person can put arbitrary live blocking or review logic into production. That breaks the separation of duties in model.md §6. Traceability is also wrong: `created_by_id` names someone who never wrote the active condition.
   - **Fix:** in `update`, set `created_by_id` to the caller (pass `CurrentUser.id()` from the controller), so the person who last edited the content is the author the approver is checked against. The other option is to reject a PATCH by anyone other than the creator with `BusinessForbiddenException`.
   - **Test:** user B creates a version, user A patches it, and A's approve returns 403.

## Notes
- `submit` and `shadow` don't check who the caller is. That is fine once finding 1 is fixed, because the approval check is tied to the content author.
- In `saveDraft` and `approve`, `users.findById(callerId).orElseThrow()` gives a 500 if a token's user was deleted. This doesn't affect security and is only a robustness point.
- `condition` accepts an unbounded JSON body. That is pre-existing behaviour (the request size is limited by the server defaults), and `ConditionValidator` limits its structure.
- Conflict details contain only status names and the first validator error. No ids, emails or stack traces leak.
- There are no new dependencies, and no `.env`, `DEPLOY_*`, `S3_*`, JWT or `SCORING_SERVICE_TOKEN` values in the diff.
