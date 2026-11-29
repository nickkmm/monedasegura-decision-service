VERDICT: PASS

## Summary
- Adds `GET /customers` (masked, paged picker) and `POST /simulator/runs`. Both are gated by `hasAuthority('SIMULATOR_RUN')`, which matches the contract's `x-required-permission`. Authorization is by permission, not role.
- The search binds `q` as a parameter and escapes the LIKE wildcards (`\`, `%`, `_`) with `ESCAPE '\'`. The document number is never searched. There is no SQL injection path.
- Customers leave the service only through `CustomerMasker.mask`, and the log line holds only the scenario, the customer id and the counts. The full name and document are never logged.
- Generated traffic goes through the existing `DecisionPipeline` and `SessionEventService`, so the scoring payload still carries no `scenario` or `source`. Results drop `scenario` through `ScenarioAccess` as `POST /transactions` does.
- No secrets, config or dependency changes. Only Java sources, a test and one AGENTS.md bullet changed.

## Findings
None.

## Notes
- `SimulationRequest.count` is capped at 50 and the endpoint needs `SIMULATOR_RUN` (ADMIN only). That keeps a single run bounded. There is no rate limit on repeated runs, but the endpoint is not public and every run is an authenticated admin action.
- `NotFoundException("Customer " + customerId + " not found")` echoes only the caller's own input. It leaks nothing.
- ORIGINATION picks document numbers from a fixed list of 8 synthetic 10-digit values, and `document_number` has no unique constraint. Generated customers can therefore share a document with each other, or by chance with a real seeded customer. It is masked everywhere, so this isn't a security problem, but a human may want the synthetic documents to be visibly fictitious.
- The native `search` query takes `page.toPageable()` with no Sort, so no client-controlled sort property reaches the SQL. The blank-`q` path sorts by the fixed `homeCity` and `id`.
- An admin can inject simulated transactions against any existing customer (`source = SIMULATOR`). This is the intended feature, and the rows are labeled, but those decisions also feed `amount_vs_avg_30d` and the other history features for that real customer.
