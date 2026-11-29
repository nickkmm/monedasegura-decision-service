VERDICT: PASS

## Summary
- Round 2 fixes the one blocking finding from round 1. `PATCH .../versions/{version}` now makes the caller the version's author (`created_by_id`).
- Because of that, the two-step check in `approve` and the DB CHECK apply to whoever last wrote the condition and action. One RISK_LEAD can no longer take over another user's DRAFT and approve it alone.
- A new test covers the attack path: B creates a version, A patches it, and A's approve returns 403.
- Nothing else changed in this round. Permissions, locking, bound SQL parameters and the absence of secrets are the same as the round-1 review found.

## Findings
None.

## Round-1 findings
1. `RuleService.update` kept the old author after an edit, so the editor could approve their own content. **Fixed** in 7a1aa34: `src/main/java/com/monedasegura/decision/rule/RuleService.java:128` sets `createdBy` to the caller, and `RuleController.update` passes `CurrentUser.id()`. The update still runs under the rule-row lock and only on a DRAFT. `approve` (line 175) compares the caller with the updated `createdBy`. The editor is still blocked when a version is rejected back to DRAFT and then edited.

## Notes
- This branch has no other way to change a version's condition or action. `shadow`, `submit` and `reject` only change the status or the reason. `backtest_json` is written only by the `/backtest` endpoint, which is out of scope here. When that endpoint is added, check that it cannot change content without making the caller the author.
- Still open from round 1, not a security issue: `users.findById(callerId).orElseThrow()` (now also at line 128) gives a 500 if a token's user was deleted.
- There are no new dependencies, and the diff has no secrets, `.env`, `DEPLOY_*` or `S3_*` values.
