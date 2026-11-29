ESCALATE

## Summary
- Round 1 built the Flyway V1 schema (15 tables) and the V2 seed (RBAC catalog, 2 inactive system users, 5 rules), plus 15 entities, repositories and enums, and a Testcontainers Postgres for tests.
- The gate passed (`./mvnw -B verify`, 10 tests, 0 failures). The code and security reviews both passed with no findings.
- The change stays inside intake's Scope, and V1/V2 match `model.md` §2, §4 and §5 where I checked them.
- It is escalated because it adds the first database migrations, adds dependencies and seeds the RBAC permissions. Once merged, V1 and V2 can never be edited.

## Why
On the merits, every acceptance criterion is met with convincing evidence, the gate and both reviews are PASS, and nothing goes beyond intake's Scope. But this project's rules require a person to check any change that adds a database migration, adds a dependency or touches permissions, and this PR does all three. The migrations are also permanent, so the nullability choices the spec listed as Assumptions need a person to confirm them.

## Acceptance criteria
1. Flyway applies V1 and V2 on an empty Testcontainers Postgres and Hibernate `validate` accepts every entity: met. `round-1/checks.log` shows `Successfully applied 2 migrations ... now at version v2`, the JPA EntityManagerFactory starting, and BUILD SUCCESS.
2. `SchemaMigrationTests` checks the 15 tables, 10 permissions, 5 roles and the 5/7/5/4/10 grants: met. The tests pass (4/4). I also checked by hand that the `role_permission` rows in V2 match the role table in model.md §4 exactly.
3. The 5 seed rules each have one ACTIVE v1 with approver different from author, and a self-approval insert is rejected: met. The tests pass, and V1 has `CHECK (approved_by_id IS NULL OR approved_by_id <> created_by_id)`. The `condition_json` values in V2 match the issue and model.md §5 exactly.
4. The repository round-trips a Transaction, a Decision with `featuresJson` and a SessionEvent with IP `203.0.113.7`, and a duplicate `idempotency_key` raises `DataIntegrityViolationException`: met. `PersistenceRepositoryTests` passes 4/4, and the log shows the `transaction_idempotency_key_key` violation.
5. The health endpoint still returns UP and the context still loads: met. Both tests pass in checks.log.
6. `docker build` succeeds: met according to build.md. The Dockerfile skips tests, and I did not re-run the build.
7. `application.yml` has validate, open-in-view false and UTC, with no datasource literals: met. I read the file.
8. V1 has the two CHECKs and `rejection_reason text`: met. I read the file.
9. The doc updates to `AGENTS.md` and `README.md` are present: met according to the diffstat and build.md.

## For the human
Recommendation: don't merge yet

The build looks correct and complete. I'm recommending against merging only until you've checked the points below, because this PR:
- adds the first database migrations (`V1__schema.sql`, `V2__seed_rbac_and_rules.sql`), which can never be edited after merge;
- adds dependencies to `pom.xml`: JPA, the Flyway starter, `flyway-database-postgresql`, the PostgreSQL driver, and Testcontainers for tests;
- seeds the permissions and role grants that all later authorization code will rely on.

Please check:
1. **Nullability in V1** (spec Assumptions). model.md doesn't say NOT NULL column by column, so the builder made every column NOT NULL except these:
   - `device.os`
   - `session_event.ip_address`
   - `transaction.category`, `counterparty`, `scenario` and `device_id` (`device_id` is guarded by its CHECK)
   - `decision.model_version_id` and `score`
   - `model_version.trained_by_id`
   - `rule.description`
   - `rule_version.approved_by_id`, `approved_at`, `backtest_json` and `rejection_reason`
   - `fraud_case.assigned_to_id`, `label`, `notes` and `resolved_at`

   The most important call is **nullable `transaction.scenario`**: it is the training label, and live API transactions don't carry one.
2. **No CHECK constraints** on `customer.country`, `transaction.currency` or `model_version.algorithm`. They rely on defaults only.
3. **The RBAC seed** in `V2__seed_rbac_and_rules.sql`: the role names and permission descriptions are paraphrased in English. The seed users are inactive, have `password_hash = '!'` and hold no roles.
4. The security review's notes for later tasks:
   - Login must reject inactive users explicitly, not rely on the `'!'` hash failing to match.
   - Emails must be normalized (for example lowercased) before saving, because `app_user.email` is unique only case-sensitively.
   - DTOs must never serialize `AppUser` directly, because it exposes the password hash.

Files to look at:
- `src/main/resources/db/migration/V1__schema.sql`
- `src/main/resources/db/migration/V2__seed_rbac_and_rules.sql`
- `pom.xml`
- `src/main/resources/application.yml`
- `src/main/java/com/monedasegura/decision/transaction/Transaction.java`
- `src/main/java/com/monedasegura/decision/customer/SessionEvent.java` (the `inet` mapping)
- `src/test/java/com/monedasegura/decision/SchemaMigrationTests.java`
- `src/test/java/com/monedasegura/decision/PersistenceRepositoryTests.java`
