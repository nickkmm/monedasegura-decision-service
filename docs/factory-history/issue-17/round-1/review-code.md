VERDICT: PASS

## Summary
- Adds the four `/cases` operations (queue, detail, take, resolve) in `cases`, matching the spec's requirements.
- The queue is one JPQL query with to-one join fetches, a count query, database paging and the BLOCK-first, score-desc-nulls-last, openedAt, id ordering.
- Take and resolve are conditional updates. The 404, 409 and 403 diagnosis runs only when the update matches 0 rows. Resolve never touches the transaction or decision.
- Reuses `TransactionQueries.response` (now public), `CustomerMasker`, and a new shared `ScenarioAccess`, which replaces the private check in `TransactionController`.
- Adds tests for the queue, detail and lifecycle, plus the AGENTS.md bullet. Checks were already green.

## Findings
None.

## Notes
- I did not run the tests. I judged the code by reading it, against `checks.md`.
- `SessionEventResponse.ipAddress` and `category` use NON_NULL. This follows the spec's assumption.
- `CaseService.take` and `resolve` re-read the case after the update. This costs one extra query, which is acceptable.
