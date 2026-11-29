VERDICT: PASS

## Summary
- Adds `POST /rules/{ruleId}/versions/{version}/backtest`, guarded by `@PreAuthorize("hasAuthority('RULE_WRITE')")`, which matches the contract's `x-required-permission`. The check is by permission, not by role.
- `BacktestService` reads resolved cases with parameterized `JdbcClient` SQL in keyset pages. The only things concatenated into the SQL are constant fragments, so user input never reaches the query text.
- The response and the stored `backtest_json` hold only aggregate counts and `runAt`. No case ids, customer data, features or scores leak.
- The run does not change any status, approver or `ActiveRuleCache` state, so it can't get around the two-step approval. It only fills the `backtest_json` that `submit` already requires.
- No secrets, no new dependencies, and no migration or config changes.

## Findings
None.

## Notes
- **Load from authorized users.** Each call scans every resolved case and holds the rule row lock (`findForUpdate`) for the whole run. Only authenticated `RULE_WRITE` users can call it, and the lock is per rule, so repeated calls can only slow down that one rule's lifecycle edits. That is acceptable for the MVP. Consider a timeout or rate limit if the case table grows large.
- **Conflict message.** The 409 detail includes the version's current status. That is not sensitive, because the caller can already read it via GET.
- **Error handling for stored JSON.** `features_json` is read from the service's own database and parsed with `JsonMapper`. If a stored value were malformed, the request would fail as a 500 with no data written. The generic exception handler is expected to keep internal details out of that response, which is existing behaviour.
- **Test cleanup.** The test file has no hard-coded tokens or credentials. Users and tokens come from `TestAuth`.
