# Rule engine: condition validation, evaluation and verdict

> Issue #11: Add the rule engine: condition validation, evaluation and verdict

## Summary
- Adds a pure rule engine in package `rule`: parse `condition_json`, validate it against `FeatureCatalog`, evaluate every ACTIVE and SHADOW version, and compute the verdict of `docs/model.md` §5.
- Adds `ActiveRuleCache`, which loads the evaluable versions from Postgres, reloads after `invalidate()` and refreshes at least every 30 s, so rule changes need no redeploy.
- Adds a `Severity` helper ordering `Verdict` and `RuleAction`.
- No endpoint, no migration and no hit persistence: those belong to later tasks.
- Tests: unit tests for the evaluator, operators and validator, plus one Testcontainers test for the cache.

## Context
- Shared spec (from the main checkout, `../monedasegura-infra/docs/`): `model.md` §2 "Rules" (`rule_version.condition_json` is `{"all":[...]}`, AND, operators `> >= < <= = != in`, may use `score`), §5 (verdict algorithm), §6 (lifecycle); `api/decision-api.yaml` `Condition` (`feature`, `op`, `value`: number, boolean, string, or an array of strings/numbers for `in`) and `ConditionSet` (`all`, `minItems: 1`). Problem `errors` items are `{field, message}`.
- `src/main/java/com/monedasegura/decision/feature/FeatureCatalog.java`: feature names and types. `FeatureCatalog.all()` returns the 19 vector features plus `score` (type `NUMBER`); `category` is `STRING` with `allowedValues()` (15 values including `unknown`). `FeatureDefinition` (`name`, `type`, `allowedValues`) and `FeatureType` (`NUMBER`, `INTEGER`, `BOOLEAN`, `STRING`) are in the same package.
- `feature/FeatureVector.java`: immutable map of the 19 vector features (`get(name)`); built only with `FeatureVector.of(map)` holding exactly the catalog names. `score` is not in the vector; it comes as the separate `Double score` argument.
- `rule/Rule.java` (`id`, `code`), `rule/RuleVersion.java` (`rule` lazy `@ManyToOne`, `version`, `conditionJson` as `Map<String,Object>` from jsonb, `action`, `status`), `rule/RuleAction.java` (`REVIEW`, `BLOCK`), `rule/RuleStatus.java`, `rule/RuleRepository.java`, `rule/RuleVersionRepository.java` (no custom queries yet).
- `decision/Verdict.java` (`APPROVE`, `REVIEW`, `BLOCK`).
- Seed rules in `src/main/resources/db/migration/V2__seed_rbac_and_rules.sql`, all version 1 and `ACTIVE`: `SCORE_BLOCK` (score >= 0.9, BLOCK), `SCORE_REVIEW` (score >= 0.6, REVIEW), `VELOCITY_1H` (tx_count_1h > 5, BLOCK), `HIGH_AMOUNT_NEW_DEVICE` (amount >= 3000000 and is_new_device = true, REVIEW), `ATO_FAILED_LOGINS` (failed_logins_1h >= 3 and is_new_device = true, BLOCK). Seed users `seed.author@monedasegura.local` / `seed.approver@monedasegura.local` exist for `created_by_id`.
- Existing pattern for a swappable data source behind a pure service: `feature/RecentActivitySource.java` (interface) with `feature/PostgresRecentActivitySource.java` (implementation) used by `feature/FeatureService.java`.
- Integration tests: `@SpringBootTest @Import(TestcontainersConfiguration.class)` (see `src/test/java/com/monedasegura/decision/feature/FeatureServiceTests.java`), Postgres `postgres:16.6-alpine` from `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java`.
- `web/ApiExceptionHandler.java` already emits `errors: [{field, message}]` for 400s; its `FieldErrorItem` record is package-private, so the rule package needs its own error type.
- The app has no `@EnableScheduling` today.

## Requirements
1. **Model.** In `com.monedasegura.decision.rule`, add records `Condition(String feature, String op, Object value)` and `ConditionSet(List<Condition> all)`, with a way to build a `ConditionSet` from the `Map<String,Object>` stored in `RuleVersion.conditionJson` (for example `ConditionSet.from(Map<String,Object>)`).
2. **Validation.** Add `ConditionValidator` (a Spring bean or a stateless class) with a method that takes the raw condition (`Map<String,Object>` / `Object` as deserialized from JSON) and returns a `List` of field errors (a new record in `rule`, e.g. `ConditionError(String field, String message)`); an empty list means valid. It reports every error it finds, with paths rooted at `condition`:
   - `all` missing, not an array or empty → error on `condition.all`.
   - an item that is not an object → `condition.all[i]`.
   - `feature` missing or not a name in `FeatureCatalog.all()` (which includes `score`) → `condition.all[i].feature`.
   - `op` missing, not one of `> >= < <= = != in`, or not allowed for the feature's type → `condition.all[i].op`. Allowed ops: `NUMBER`, `INTEGER` (and `score`): all seven; `BOOLEAN`: `=` and `!=`; `STRING`: `=`, `!=`, `in`.
   - `value` of the wrong shape → `condition.all[i].value`: numeric features need a JSON number (a numeric string such as `"5"` is rejected); booleans need a JSON boolean; strings need a JSON string; `in` needs a non-empty array whose every element has the feature's type; for `category`, every string (scalar or array element) must be one of `FeatureCatalog`'s `allowedValues`.
   Messages are English.
3. **Evaluation.** Add `RuleEvaluator` (Spring `@Service`) with `Evaluation evaluate(FeatureVector features, Double score)`, where `Evaluation(Verdict verdict, List<RuleHitResult> hits)` and `RuleHitResult(UUID ruleVersionId, UUID ruleId, String ruleCode, int version, RuleAction action, boolean matched, boolean shadow)`:
   - it evaluates every version given by the rule source (requirement 5), producing exactly one hit per version, matched or not, with `shadow = (status == SHADOW)`;
   - a version matches when every condition in `all` holds;
   - a condition on `score` never holds when `score` is null; a condition on a feature whose value in the vector is null never holds;
   - numeric comparison converts both sides with `Number.doubleValue()` (so `5`, `5L`, `5.0` and `BigDecimal` 5 compare equal); `=`/`!=` on booleans and strings use `equals`; `in` holds when the actual value equals any element (numeric elements compared as doubles);
   - verdict = the most severe `action` among matched non-shadow (ACTIVE) versions using `Severity`, `APPROVE` if none; SHADOW hits never affect it;
   - it does no I/O beyond reading the rule source, and writes nothing.
4. **Severity.** Add `Severity` with static helpers that order `Verdict` (`APPROVE` < `REVIEW` < `BLOCK`) and `RuleAction` (`REVIEW` < `BLOCK`), and convert a `RuleAction` to the corresponding `Verdict` (e.g. `Severity.toVerdict(RuleAction)`, `Severity.max(Verdict, Verdict)` / a comparator).
5. **Rule source and cache.** Follow the `RecentActivitySource` pattern: an interface in `rule` (e.g. `ActiveRuleSource` with `List<ActiveRule> rules()`) that `RuleEvaluator` depends on, where `ActiveRule` is an immutable snapshot (`ruleVersionId`, `ruleId`, `ruleCode`, `version`, `action`, `status`, parsed `ConditionSet`) that does not hold JPA entities. `ActiveRuleCache` is the Spring `@Component` implementing it:
   - it loads every `rule_version` with status `ACTIVE` or `SHADOW` together with its rule's `code` (one query with a fetch join or a projection; add the query method to `RuleVersionRepository` if needed), in a read-only transaction;
   - it holds an immutable snapshot; `invalidate()` makes the next `rules()` call reload from the database;
   - `rules()` also reloads when the snapshot is older than 30 s (checked on access; no scheduler is needed);
   - it is thread-safe (concurrent callers never see a partially built list).
6. **Docs.** Add one bullet to the "This repo (monedasegura-decision-service)" section of `AGENTS.md` saying that rule evaluation goes through `rule.RuleEvaluator`, conditions are validated with `rule.ConditionValidator`, and any code that changes a rule version's status must call `rule.ActiveRuleCache.invalidate()`.
7. **Tests.** Add the tests listed in the acceptance criteria under `src/test/java/com/monedasegura/decision/rule/`. Unit tests build `FeatureVector`s with all 19 catalog features (a small helper that starts from neutral values and overrides some is fine) and a fake `ActiveRuleSource`; they need no Spring context.

## Acceptance criteria
1. `RuleEvaluatorTests` (unit) uses the five seed rules from V2 (same codes, conditions and actions, all ACTIVE) and a vector with neutral values (`tx_count_1h` 0, `failed_logins_1h` 0, `is_new_device` false, `amount` 100000) unless overridden. It asserts: score 0.95 → `BLOCK`; score 0.7 → `REVIEW`; score 0.2 with `tx_count_1h` 6 → `BLOCK`; score null with `amount` 3500000 and `is_new_device` true → `REVIEW`, and the `SCORE_BLOCK` and `SCORE_REVIEW` hits are present with `matched=false`. Each case returns exactly five hits. Verify with `./mvnw -B verify` (or `-Dtest=RuleEvaluatorTests`).
2. A test in `RuleEvaluatorTests` adds a SHADOW version with action `BLOCK` that matches a vector on which every ACTIVE rule fails: the verdict is `APPROVE` and the hits contain that version with `matched=true, shadow=true`.
3. A `@ParameterizedTest` in `RuleEvaluatorTests` (or a dedicated `ConditionEvaluationTests`) covers each of `>`, `>=`, `<`, `<=`, `=`, `!=`, `in` with at least one matching and one non-matching case, including `in` on `category`, `!=` on a boolean, `=` between an integer threshold and a double value (5 vs 5.0), and `in` with numeric elements.
4. `ConditionValidatorTests` (unit): each of these is rejected with the given field path in the returned errors: unknown feature (`condition.all[0].feature`), `>` on `is_new_device` (`condition.all[0].op`), a string value for `amount` (`condition.all[0].value`), an unknown category (`condition.all[0].value`), empty `all` (`condition.all`). Each of the five seed conditions validates with no errors.
5. `ActiveRuleCacheTests` (`@SpringBootTest` + `TestcontainersConfiguration`): after a first `rules()` / evaluation, the test inserts a new rule with an ACTIVE version (created by a seed user), calls `invalidate()`, and the next `RuleEvaluator.evaluate(...)` returns a hit for the new version (and, where its condition matches, the verdict reflects it). The test also shows that versions in other statuses (e.g. `DRAFT`) are not loaded.
6. `Severity` ordering is covered by a unit test (`BLOCK` > `REVIEW` > `APPROVE`; `RuleAction.BLOCK` > `RuleAction.REVIEW`).
7. `AGENTS.md` contains the bullet of requirement 6.
8. `git diff origin/develop --stat` shows no change under `src/main/resources/db/migration/` and no new `@RestController`.

## Out of scope
- Rule CRUD endpoints, lifecycle transitions (DRAFT → SHADOW, approval, retirement), backtests, shadow statistics.
- Persisting `decision_rule_hit` rows or creating `decision` rows (the ingestion task does it).
- Calling the scoring-service, circuit breakers, Redis or Kafka.
- Wiring `ConditionValidator` into `ApiExceptionHandler` or any 400 response.
- New migrations, seed changes, or edits to `../monedasegura-infra`.
- Operators, combinators (`any`, `not`, nesting) or features beyond those in the contract.
- Scheduled jobs, `@EnableScheduling`, or a configurable refresh interval.
- Any change to `factory/checks.sh` or `factory/config.json`.

## Assumptions
- A condition on a feature whose vector value is null never matches, just like a null `score`. Reason: same rule as §5 point 4, and no feature should accidentally trigger a rule.
- `in` requires a non-empty array, and `=`/`!=` require a scalar. Reason: an empty `in` can never match and is almost certainly an authoring error.
- Numeric features reject numeric strings like `"5"`. Reason: the issue requires "numeric values" and the contract types `value` as a JSON number.
- `INTEGER` features accept decimal thresholds (e.g. `tx_count_1h > 5.5`). Reason: the issue says numbers compare as doubles and lists one rule set for number/integer.
- `score` values are not range-checked (0..1) by the validator. Reason: the issue does not ask for it; a later task can add it.
- The 30 s refresh is checked lazily on `rules()` rather than by a scheduler. Reason: this is the smallest way to meet "at most every 30 s" without adding scheduling to the app.
- `RuleEvaluator` reads rules through an `ActiveRuleSource` interface implemented by `ActiveRuleCache`. Reason: this keeps the evaluator unit-testable without a database, following the existing `RecentActivitySource` pattern.
