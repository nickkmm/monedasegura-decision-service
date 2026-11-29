VERDICT: PASS

## Summary
- Adds the four `/cases` operations (queue, detail, take, resolve). Each one has the `@PreAuthorize("hasAuthority(...)")` permission that its `x-required-permission` in `decision-api.yaml` names: `CASE_READ` to read, `CASE_RESOLVE` to take and resolve.
- Take and resolve are conditional updates bound to `CurrentUser.id()` from the JWT. Only the assignee can resolve (403 otherwise), and two concurrent takes can't both win.
- Customer data leaves only through `CustomerMasker`, `scenario` is gated by the shared `ScenarioAccess` (`DASHBOARD_READ`), and the `cases` package logs nothing.
- All queries are parameterized JPQL or native SQL. No secrets, config or dependency changes.

## Findings
None.

## Notes
- Problem+json details on 404/409/403 echo only the case UUID the caller sent. No other ids, personal data or internal errors are exposed.
- `assignedTo` exposes `UserRef {id, fullName}` of the staff member, as the contract asks. That is employee data, not customer personal data.
- `recentSessionEvents` returns `ipAddress` as the contract defines it. Every `CASE_READ` holder (including AUDITOR and DATA_SCIENTIST) can see customers' IP addresses. That is a contract-level privacy choice, not a defect in this branch. Worth confirming in `model.md` or the contract if IPs should be masked like name and document.
- The rest is not new to this branch. The caller's id comes from the JWT subject, and nothing checks that the user is still active before a take or resolve. A deactivated user with a token that hasn't expired yet could still take a case until it expires. Token lifetime is what limits this.
