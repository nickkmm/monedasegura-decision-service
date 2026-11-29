# Rules API with versioning, shadow mode and two-step approval

> Issue #14: Add the rules API with versioning, shadow mode and two-step approval

## Summary
- Adds every `rules` operation of `decision-api.yaml` except `/backtest`: list, create, detail, version, new version, edit DRAFT, shadow, submit, approve and reject.
- Implements the lifecycle of `docs/model.md` §6. The approval endpoint itself rejects self-approval with a 403 problem+json, so the V1 CHECK constraint never fires. Activating a version retires the previous ACTIVE one in the same transaction, under a lock on the rule row.
- Every change calls `ActiveRuleCache.invalidate()` after commit, so the decision path picks up approvals without a restart.
- No migration and no shared-doc change: the schema (`V1__schema.sql`) and the contract already have every column and field.
- `POST /transactions` (#13) is not on `develop` yet, so tests seed decisions and shadow hits directly, and AC 3 is checked through `RuleEvaluator`.

## Context
Shared spec, read from the main checkout: `../monedasegura-infra/docs/api/decision-api.yaml` (the `/rules` paths, about lines 290-480; the schemas `RuleInput`, `RuleVersionInput`, `RuleVersion`, `RuleSummary`, `RuleDetail`, `ShadowStats`, `UserRef`, `Backtest`, `Problem`), and `../monedasegura-infra/docs/model.md` §2 (Rules), §5 and §6.

What already exists in the worktree (`src/main/java/com/monedasegura/decision/`):
- **Entities and repositories:**
  - `rule/Rule.java`: id, code, name, description, createdAt.
  - `rule/RuleVersion.java`: rule, createdBy, approvedBy (`AppUser`, LAZY), version, `conditionJson` (`Map`, jsonb), action, status, `backtestJson` (`Map`, jsonb), createdAt, approvedAt, rejectionReason.
  - `rule/RuleRepository.java` (`findByCode`) and `rule/RuleVersionRepository.java` (`findWithRuleByStatusIn`).
  - `rule/RuleStatus.java`, `rule/RuleAction.java`.
  - `decision/Decision.java` (verdict, decidedAt) and `decision/DecisionRuleHit.java` (decision, ruleVersion, matched, shadow), with their repositories.
- **Engine:**
  - `rule/ConditionValidator.validate(Object)` returns `List<ConditionError(field, message)>`, with paths already rooted at `condition`, e.g. `condition.all[0].op`.
  - `rule/ActiveRuleCache` holds the ACTIVE and SHADOW versions and reloads after `invalidate()`.
  - `rule/RuleEvaluator.evaluate(FeatureVector, Double)`.
  - `rule/Severity` orders verdicts and actions.
- **Schema** (`src/main/resources/db/migration/V1__schema.sql`):
  - `rule.code` is UNIQUE, and `rule_version` has UNIQUE (`rule_id`, `version`).
  - `CHECK (approved_by_id IS NULL OR approved_by_id <> created_by_id)`.
  - There is no unique index enforcing one ACTIVE version per rule, so the code must guarantee it.
  - `V2__seed_rbac_and_rules.sql` seeds five ACTIVE v1 rules, created by `seed.author@monedasegura.local` and approved by `seed.approver@...`. It grants RULE_READ, RULE_WRITE and RULE_APPROVE to RISK_LEAD, and only RULE_READ to ANALYST, DATA_SCIENTIST and AUDITOR.
- **Web and auth helpers:**
  - `web/ApiExceptionHandler.java` turns `NotFoundException` into 404, `ConflictException` into 409, `BusinessForbiddenException` into 403 and `AccessDeniedException` into 403, all as problem+json. Bean-validation errors become 400 with `errors: [{field, message}]`. It has no exception yet for carrying custom field errors, such as condition errors, into that 400 shape.
  - `rbac/CurrentUser.id()` gives the caller.
  - `rbac/UserAdminController.java` shows the controller pattern (`@PreAuthorize("hasAuthority('...')")`, `@Valid @RequestBody`, `@ResponseStatus(CREATED)`).
  - `rbac/AppUser.getFullName()` exists. There is no `UserRef` record yet.
- **Tests:**
  - `src/test/java/com/monedasegura/decision/rbac/TestAuth.java` creates users and tokens.
  - `rbac/UserAdminControllerTests.java` shows the MockMvc pattern (`@SpringBootTest @AutoConfigureMockMvc @Import({TestcontainersConfiguration.class, TestAuth.class})`, Jackson 3 `tools.jackson` `JsonMapper`).
  - `rule/ActiveRuleCacheTests.java` and `rule/RuleFixtures.java` show how to insert rule rows with SQL and build feature vectors (`RuleFixtures.vector(...)`).
  - Test classes with the same configuration share one Spring context, and so one Postgres container.

## Requirements
1. **Controller and service in the `rule` package.** Add a `RuleController`, with `@PreAuthorize("hasAuthority('<x-required-permission>')")` on every operation, and a transactional service behind it:
   - `GET /rules` and `GET /rules/{ruleId}/versions/{version}`, plus `GET /rules/{ruleId}`: `RULE_READ`.
   - `POST /rules`, `POST /rules/{ruleId}/versions`, `PATCH /rules/{ruleId}/versions/{version}`, `.../shadow` and `.../submit`: `RULE_WRITE`.
   - `.../approve` and `.../reject`: `RULE_APPROVE`.
2. **Response shapes.** They follow the contract exactly, in camelCase:
   - `RuleVersion`: `ruleId, version, condition, action, status, createdBy, createdAt, approvedBy, approvedAt, rejectionReason, shadowStats, backtest`.
   - `RuleSummary`: `id, code, name, description, activeVersion, latestVersion`.
   - `RuleDetail`: the `RuleSummary` fields plus `versions`, newest first.
   - `createdBy` and `approvedBy` are a `UserRef {id, fullName}`. Add it as a record in the `rbac` package so cases can reuse it.
   - Nullable fields (`approvedBy`, `approvedAt`, `rejectionReason`, `shadowStats`, `backtest`, `activeVersion`) are present as `null` when empty.
   - `backtest` is the stored `backtest_json` object as-is, or `null`.
3. **`GET /rules`.** Returns every rule ordered by `code`. `activeVersion` is the ACTIVE version or `null`, and `latestVersion` is the highest-numbered version. Don't run one query per rule (no N+1).
4. **`POST /rules` (`RuleInput`).** Validation:
   - `code` is required and matches `^[A-Z][A-Z0-9_]{2,39}$`.
   - `name` is required, not blank and at most 120 characters.
   - `description` is optional.
   - `action` is required.
   - `condition` is required. Bind it as a raw JSON value (`Object`) and validate it with `ConditionValidator`.

   Errors:
   - Any validation error returns 400 problem+json, with `errors[].field` equal to the validator's path (e.g. `condition.all[0].op`) or the bean field name (e.g. `code`).
   - A duplicate code returns 409. That includes a concurrent duplicate that only the UNIQUE constraint catches, so a `DataIntegrityViolationException` must become a 409, never a 500.

   On success it creates the rule and version 1 as `DRAFT` with `created_by_id` set to the caller, and returns 201 with a `RuleDetail`.
5. **Condition errors as 400.** Add one exception to the `web` package, for example `FieldValidationException`, that carries a list of `{field, message}` items. Handle it in `ApiExceptionHandler` as a 400 with the same `errors` shape as bean-validation errors. Use it for condition errors from every endpoint that accepts a condition.
6. **`GET /rules/{ruleId}` and `GET /rules/{ruleId}/versions/{version}`.** They return a `RuleDetail` and a `RuleVersion`. An unknown rule, or an unknown version of a known rule, returns 404 (`NotFoundException`).
7. **`POST /rules/{ruleId}/versions` (`RuleVersionInput`).** Validates the condition as in requirements 4-5, then creates a new `DRAFT` numbered max(version) + 1, created by the caller. Returns 201 with a `RuleVersion`, or 404 for an unknown rule.
8. **`PATCH /rules/{ruleId}/versions/{version}` (`RuleVersionInput`).** Only a `DRAFT` can be edited; any other status returns 409. It validates the condition, replaces `condition_json` and `action`, and sets `backtest_json` to null. It returns 200 with the `RuleVersion`. ACTIVE and RETIRED versions are never modified by any endpoint, apart from the ACTIVE → RETIRED transition in requirement 11.
9. **`/shadow`: DRAFT → SHADOW.** Any other status returns 409. The stored condition is re-validated with `ConditionValidator`. If it no longer validates, the endpoint returns 409 with a detail that names the first error, because the contract lists no 400 for this operation.
10. **`/submit`: SHADOW → PENDING_APPROVAL.** Any other status returns 409. Two conditions must hold:
    - at least one `decision_rule_hit` row for this version with `shadow = true`;
    - a non-null `backtest_json`.

    Otherwise it returns 409, and the detail names what is missing ("no shadow results", "no backtest", or both). On success it clears `rejection_reason`.
11. **`/approve`: PENDING_APPROVAL → ACTIVE.** The checks run in this order: 404, then 409 if the version is not PENDING_APPROVAL, then 403 (`BusinessForbiddenException`) if the caller is `created_by_id`. All three run before any write, so the DB CHECK never fires. On success:
    - set `approved_by_id` to the caller and `approved_at` to now;
    - in the same database transaction, set any other ACTIVE version of the same rule to RETIRED. Its `approved_by`/`approved_at` stay unchanged.
12. **`/reject` (`{reason}`): PENDING_APPROVAL → DRAFT.** `reason` is required, not blank and at most 1000 characters (otherwise 400). Any other status returns 409. It stores `rejection_reason`.
13. **Concurrency.** Every operation that creates or changes a version of a rule must first lock that rule's row, for example with a `@Lock(PESSIMISTIC_WRITE)` find in `RuleRepository`. Version numbering and state checks then run under the lock, so two concurrent approvals of different versions of one rule can never leave two ACTIVE versions. Version numbering and state checks are the create-version, patch and transition operations.
14. **Cache invalidation.** Every successful change calls `ActiveRuleCache.invalidate()` after its transaction commits, so a reload can never read pre-commit state. A change is any create, patch or transition. Use a `TransactionSynchronization.afterCommit`, or call it after the transactional service method returns.
15. **`shadowStats`.** It is non-null for a version whose status is `SHADOW` or that has at least one shadow hit, and `null` otherwise. It is computed with aggregate SQL over `decision_rule_hit h JOIN decision d` where `h.shadow = true`:
    - `since`: `min(d.decided_at)`, or the version's `created_at` when it has no hits;
    - `evaluated`: `count(*)`;
    - `matched`: count with `h.matched`;
    - `verdictChanges`: count of matched hits whose `rule_version.action` is more severe than `d.verdict`. With `APPROVE < REVIEW < BLOCK`, that is BLOCK over APPROVE or REVIEW, and REVIEW over APPROVE.

    Responses that contain several versions get their stats from one grouped query per request, not one per version.
16. **Tests.** Add `src/test/java/com/monedasegura/decision/rule/RuleLifecycleTests.java`, a MockMvc and Testcontainers test using `TestAuth`, covering acceptance criteria 1-5. Rules about the test data:
    - Seed decisions, transactions and shadow hits with SQL, because there is no `POST /transactions` yet. Set `backtest_json` directly with SQL.
    - Use unique rule codes per test, apart from `NIGHT_TRANSFER` in AC 1.
    - Clean up in `@AfterEach`: delete the hits, decisions, transactions, versions and rules the test committed, then call `ActiveRuleCache.invalidate()`. That way no ACTIVE or SHADOW version leaks into other test classes that share the container.
    - Never change a seed rule.
17. **Docs.** In `AGENTS.md`, under "This repo":
    - add the new `web` exception to the list in the **Endpoints** bullet;
    - add one sentence to the **Rules** bullet: rule lifecycle changes go through the rule service, which locks the rule row and invalidates `ActiveRuleCache` after commit.

## Acceptance criteria
All of these are verified by tests in `RuleLifecycleTests`, which `./mvnw -B verify` runs.

1. **Create, shadow and submit.**
   - A RISK_LEAD `POST /rules` with code `NIGHT_TRANSFER` and condition `{"all":[{"feature":"is_night","op":"=","value":true}]}` returns 201. The `RuleDetail` has one version: `version` 1, `status` `DRAFT`, `createdBy.id` = that user.
   - `POST .../versions/1/shadow` returns 200 with `status` `SHADOW`.
   - `POST .../versions/1/submit` with no shadow hits returns 409, with a `detail` mentioning shadow results.
   - The test then inserts a transaction, a decision and a `decision_rule_hit` (`shadow = true`) for v1, and sets `backtest_json` with SQL. `submit` then returns 200 with `status` `PENDING_APPROVAL`.
2. **Two-step approval.**
   - The creator's `POST .../versions/1/approve` returns 403 problem+json (`Content-Type: application/problem+json`, `status` 403), and v1 stays `PENDING_APPROVAL`.
   - A user without `RULE_APPROVE` (an ANALYST) approving returns 403.
   - A second RISK_LEAD approving returns 200 with `status` `ACTIVE`, `approvedBy.id` = the second user and `approvedAt` non-null.
   - Then v2 is taken to ACTIVE: `POST /rules/{id}/versions` returns 201 with `version` 2, `DRAFT`, followed by shadow, a seeded hit and backtest, submit and approve by the other user. `GET /rules/{id}` then shows v1 `RETIRED`, v2 `ACTIVE`, versions ordered `[2, 1]` and `activeVersion.version` = 2. A SQL count of ACTIVE versions for the rule is 1.
3. **No restart needed.** After v1's approval, without calling `invalidate()` from the test, `RuleEvaluator.evaluate(RuleFixtures-style vector with is_night=true, 0.1)` returns a hit for v1 with `shadow = false`, and its action counts toward the verdict. After v2's approval, the hits contain v2 and do not contain v1.
4. **Errors.**
   - `POST .../reject` with `{"reason":"Too broad"}` on a PENDING_APPROVAL version returns 200 with `status` `DRAFT` and `rejectionReason` `"Too broad"`. A later submit clears it: `rejectionReason` is null after the version is taken through shadow and submit again.
   - `PATCH` on an ACTIVE version returns 409.
   - `POST /rules` with `{"feature":"is_night","op":">","value":true}` returns 400 with an `errors` item whose `field` is `condition.all[0].op`.
   - `POST /rules` with a code that already exists (e.g. `SCORE_BLOCK`) returns 409.
   - `POST /rules` with a lowercase code returns 400 with `field` `code`.
   - An ANALYST's `POST /rules` returns 403.
   - `GET /rules/{random uuid}` returns 404.
5. **Shadow statistics.** For a SHADOW version with action `BLOCK`, the test seeds shadow hits on decisions with known verdicts: an unmatched hit on APPROVE, a matched hit on APPROVE, a matched hit on REVIEW and a matched hit on BLOCK, each with a distinct `decided_at`. `GET .../versions/{v}` then returns:
   - `shadowStats.evaluated` = 4, `matched` = 3, `verdictChanges` = 2;
   - `since` = the earliest seeded `decided_at`;
   - `backtest` = null.

   A DRAFT version that never ran in shadow has `shadowStats` = null.
6. **Docs.** `AGENTS.md` names the new `web` exception in the Endpoints bullet, and in the Rules bullet says lifecycle changes lock the rule row and invalidate the cache after commit.

## Out of scope
- `POST /rules/{ruleId}/versions/{version}/backtest`, and computing a backtest in any form.
- Deleting rules or versions, and editing a rule's `name`/`description` after creation.
- An audit log, events or Kafka publishing on rule changes.
- `POST /transactions`, a decision service, or writing `decision_rule_hit` rows from production code (#13). Also an end-to-end test through `POST /transactions`.
- Any Flyway migration, including a partial unique index for one ACTIVE version per rule. The lock in requirement 13 is the guarantee.
- Edits to `../monedasegura-infra` docs, to `factory/checks.sh` or to `factory/config.json`.
- Pagination of `GET /rules`, since the contract returns a plain array. Also filters, and extra endpoints or fields not in the contract.
- Changing `ActiveRuleCache`, `RuleEvaluator` or `ConditionValidator` behaviour.

## Assumptions
- **`shadowStats` is null for versions that never ran in shadow** (not SHADOW and no shadow hits), such as the seeded ACTIVE versions. The schema keeps no status history, so the hits are the only evidence of past shadow mode.
- **`shadowStats` and `backtest` are filled on every `RuleVersion` in every response**, not only the single-version GET. A null on a shadowed version in a list would be misleading, and one grouped query keeps the cost low.
- **A `/shadow` call whose stored condition no longer validates returns 409, not 400.** The contract lists no 400 for that operation.
- **`/approve` checks the state (409) before self-approval (403).** A non-pending version can't be approved by anyone, so the state error is the more useful one.
- **The creator may reject their own PENDING version.** Separation of duties in §6 covers activation only, and rejecting doesn't change live behaviour.
- **Several DRAFT/SHADOW versions of one rule may coexist, and `POST .../versions` never returns 409.** The contract lists no 409 for it, and §6 only limits ACTIVE to one.
- **`reject.reason` must not be blank.** §6 says "a reason is required".
- **Bean-validation errors on `RuleInput` are reported before condition errors**, so a request with both reports only the bean errors. Spring validates `@Valid` bodies before the handler runs, and merging the two is not worth the complexity.
- **`backtest` returns `backtest_json` verbatim.** The backtest task that writes it will produce the contract's `Backtest` shape.
