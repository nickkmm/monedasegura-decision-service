DECISION: ACCEPT
RISK: high
SURFACES: security
RESCOPED: yes

## Summary
- Accepted: the rules API (list, create, detail, versions, edit DRAFT, shadow, submit, approve, reject) with the lifecycle and two-step approval of `docs/model.md` §6. The backtest endpoint stays out.
- Both dependencies are merged: the rule engine (#11: `ConditionValidator`, `RuleEvaluator`, `ActiveRuleCache`) and auth (#8: `CurrentUser`, `TestAuth`, the `web` exceptions). The contract already defines every operation and schema, so the shared docs don't need to change first.
- One small rescope: `POST /transactions` (#13) is not on `develop` yet. Tests insert decisions and shadow hits directly, and AC 3 is checked through `RuleEvaluator`/`ActiveRuleCache` rather than a real transaction.
- The operator's follow-up from the #7 review is in scope. The approval endpoint itself rejects self-approval with a 403 problem+json, so the database CHECK never has to fire.
- Rated high risk because this is permission-gated separation of duties, and approval changes live decision behaviour.

## Scope
Build the `rule` operations from `decision-api.yaml`, except `/backtest`, as the issue specifies:
- `GET /rules` (`RULE_READ`): every rule ordered by code, each with `activeVersion` (or null) and `latestVersion`.
- `POST /rules` (`RULE_WRITE`): validates the code pattern `^[A-Z][A-Z0-9_]{2,39}$` and checks the condition with `ConditionValidator`. Validation errors return 400 with field paths such as `condition.all[0].op`, and a duplicate code returns 409. Creates the rule and v1 `DRAFT` with `createdBy` set to the caller, then returns 201 `RuleDetail`.
- `GET /rules/{ruleId}` (`RuleDetail`, versions newest first) and `GET /rules/{ruleId}/versions/{version}` (`RuleVersion` with `shadowStats`, plus `backtest` from `backtest_json` or null). Unknown ids return 404.
- `POST /rules/{ruleId}/versions` creates a new DRAFT numbered max + 1 and returns 201. `PATCH .../versions/{version}` edits only a DRAFT and clears its `backtest_json`. Any other status returns 409.
- Transitions each return the `RuleVersion`. An unknown rule or version returns 404, and a wrong state returns 409:
  - `/shadow`: DRAFT → SHADOW. The condition must still validate.
  - `/submit`: SHADOW → PENDING_APPROVAL. Requires at least one shadow `decision_rule_hit` and a non-null `backtest_json`. Otherwise it returns 409, and the detail names what is missing. Clears `rejection_reason`.
  - `/approve` (`RULE_APPROVE`): PENDING_APPROVAL → ACTIVE. Sets `approvedBy` to the caller and `approvedAt` to now. The creator approving returns a 403 problem+json (`BusinessForbiddenException`), checked in code before any write. The previous ACTIVE version of the same rule moves to RETIRED in the same database transaction. Two approvals racing on one rule must still leave exactly one ACTIVE version, for example by locking the rule row.
  - `/reject` (`RULE_APPROVE`, `reason` ≤ 1000 chars): PENDING_APPROVAL → DRAFT and stores `rejectionReason`.
- ACTIVE and RETIRED versions are never edited. Every change calls `ActiveRuleCache.invalidate()`, after the transaction commits, so the decision path never reloads stale state.
- `shadowStats` covers versions that are or were in SHADOW. It is computed with aggregate SQL over `decision_rule_hit` with `shadow = true`:
  - `since`: the earliest `decided_at` of those hits, or the version's `created_at` if it has none.
  - `evaluated`: the number of shadow hits.
  - `matched`: the number of matched shadow hits.
  - `verdictChanges`: matched hits whose action is more severe than the decision's verdict.
- `createdBy` and `approvedBy` are returned as `UserRef`.
- Tests for acceptance criteria 1 to 5, with these adjustments because `POST /transactions` doesn't exist yet:
  - AC 1: insert the shadow hit (and its transaction and decision) directly.
  - AC 3: after approval, without a restart, the next `RuleEvaluator` evaluation sees the new version as ACTIVE and the retired one is gone.
  - AC 5: build the scripted decisions and hits directly.
  - Each 403 path uses a user without the permission (an ANALYST creating a rule, and a user without `RULE_APPROVE` approving).

Left out:
- The backtest endpoint.
- Deleting rules.
- Editing rule name or description after creation.
- An audit log.
- An end-to-end test through `POST /transactions`. That can be added once #13 lands.

## Why
Every operation and schema the issue names is already in `monedasegura-infra/docs/api/decision-api.yaml` (`/rules` operations at lines 290-480, `RuleVersionInput`, `ShadowStats`, `rejectionReason`). The columns already exist on the `rule/RuleVersion` entity (`created_by_id`, `approved_by_id`, `approved_at`, `backtest_json`, `rejection_reason`), so no docs change or migration is needed. The engine pieces (`ConditionValidator`, `RuleEvaluator`, `ActiveRuleCache`) and the `web`/`rbac` helpers are on `develop`. The only gap is that no `/transactions` controller exists yet (#13 is still in progress), so the tests seed decisions directly instead of going through that endpoint. The task is large, but every part is the same lifecycle, so it stays one PR.
