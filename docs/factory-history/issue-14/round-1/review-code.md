VERDICT: PASS

## Summary
- Adds RuleController and a transactional RuleService covering every rules operation except backtest, in line with the spec.
- Every create, version and transition call locks the rule row first (`findForUpdate`), and `ActiveRuleCache.invalidate()` runs in `afterCommit`.
- Approve checks 404, then 409, then 403 before any write. It retires the previous ACTIVE version in the same transaction.
- `shadowStats` comes from one grouped SQL query per request, and the list endpoint avoids N+1.
- `FieldValidationException` is handled as a 400 with the same `errors` shape as bean validation, and a duplicate code becomes a 409 (pre-check plus a caught constraint violation). AGENTS.md is updated. `RuleLifecycleTests` was added, and `checks.md` shows a successful build.

## Findings
None.

## Notes
- `RuleService.list()` fetches every version of every rule. That is fine for the MVP and the spec's no-pagination contract.
- The verdict-change SQL treats any non-BLOCK action as REVIEW. That is correct while `RuleAction` has only REVIEW and BLOCK.
