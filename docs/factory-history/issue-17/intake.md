DECISION: ACCEPT
RISK: high
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: case queue, case detail, take and resolve in package `cases`.
- The contract (`/cases`, `/cases/{caseId}`, `/take`, `/resolve`, `CaseSummary`, `CaseDetail`) and the `fraud_case` schema already exist in `monedasegura-infra`, so no doc change has to come first.
- The dependency #13 (POST /transactions, PR #37) is merged, so the `Decision` mapping and the `scenario` visibility rule are there to reuse.
- Rated high risk: concurrent take, assignee-only resolve, permission checks, and customer personal data that must be masked.

## Scope
Build the four operations in `monedasegura-infra/docs/api/decision-api.yaml` exactly as specified:

- **`GET /cases`** (`CASE_READ`): `status` filter as a comma list (default `OPEN,IN_REVIEW`), plus `verdict`, `assignedToMe` (default false), `page` and `size` through `web.PageParams` (so `size=101` gives 400). Sort order: `BLOCK` first, then score from highest to lowest with null (degraded) scores last, then `openedAt` oldest first. Run it as one query with joins and paging in the database. Each item is a `CaseSummary`: verdict, score and degraded come from the case's decision; amount and category from its transaction; the customer is masked; `assignedTo` is a `UserRef` or null. The response is `PageMeta` plus `items`.
- **`GET /cases/{caseId}`** (`CASE_READ`): returns a `CaseDetail`, which is the summary plus `notes`, the `transaction`, and the `decision` built with the same mapping as `GET /transactions/{id}` (features and rule hits included). It also returns `recentTransactions` (the customer's last 10 transactions strictly before this one, newest first) and `recentSessionEvents` (the customer's events in the 24 h before the transaction, newest first). An unknown id gives 404.
- **`POST /cases/{caseId}/take`** (`CASE_RESOLVE`): works only on an `OPEN` case. It sets `assigned_to_id` to the current user and the status to `IN_REVIEW`, using a conditional update so two concurrent takes give exactly one 200 and one 409. Any other status gives 409; an unknown id gives 404. It returns a `CaseSummary`.
- **`POST /cases/{caseId}/resolve`** (`CASE_RESOLVE`), with body `{label, notes ≤ 2000}`: works only on an `IN_REVIEW` case (otherwise 409) and only for the assigned analyst (otherwise 403 problem+json through `BusinessForbiddenException`). An invalid or missing label, or notes that are too long, give 400. It sets `label`, `notes`, `RESOLVED` and `resolved_at`. It never changes the transaction or the decision.
- **Masking**: the customer's full name and document number (for example `****4821`) are masked in every queue and detail response and never logged in clear, as asked in the follow-up comment from the security review of #7.
- **`scenario`** on nested transactions follows the same `DASHBOARD_READ` visibility rule as the ingestion task.
- **Tests**: acceptance criteria 1 to 5, including the ordering case, the filters, paging, the concurrent take, the 403 for a non-assignee, and an AUDITOR who can read but gets 403 on take and resolve.

Out of scope, as the issue says: automatic assignment, reopening a case, releasing or reprocessing a transaction, and notifications.

## Why
The request is clear and matches the contract and `docs/model.md` §7. The entities it needs (`cases.FraudCase`, `CaseStatus`, `CaseLabel`, `decision.Decision`, `customer.SessionEvent`) and the shared `web` and `rbac` helpers are already in the code. Four endpoints in one module make one reasonably sized PR. The risk is high because of the concurrency guard, the authorization rules and the personal data, so it should get a security review.

## Questions
