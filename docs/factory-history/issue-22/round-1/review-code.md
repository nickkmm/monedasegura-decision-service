VERDICT: PASS

## Summary
- Adds `GET /customers`, a masked picker with escaped, case-insensitive ILIKE on the home city or first name word. It is ordered by city then id, and never searches the document.
- Adds `POST /simulator/runs` for NORMAL, CARD_FRAUD, ATO and ORIGINATION. Events are time-sorted and submitted one at a time through `DecisionPipeline` and `SessionEventService` with fresh keys. The run is not wrapped in a transaction.
- Randomness comes only from an injectable `RandomGenerator` bean. `now` is captured once, and the CARD_FRAUD burst moves back a day if it would end in the future.
- ORIGINATION inserts the customer with SQL to keep `created_at`. The result is masked, and `scenario` is dropped by `ScenarioAccess`.
- `SimulatorTests` covers the acceptance criteria, `AGENTS.md` has the Simulator bullet, and checks passed.

## Findings
None.

## Notes
- The ATO scenario uses separate new devices per transfer (spec Assumption 1). This is a product decision a human should confirm.
- `SimulatorService.newCustomer` relies on the fixed document list. Document numbers repeat across runs. This is fine only if `customer.document_number` has no unique constraint, and the passing tests suggest it doesn't.
