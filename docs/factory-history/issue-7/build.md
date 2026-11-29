STATUS: READY

# Build: Postgres schema, Flyway V1/V2, JPA entities and Testcontainers

## Summary
- Flyway `V1__schema.sql` creates the 15 tables of model.md §2, with their FKs, uniques, indexes, enum CHECKs, and the two extra CHECKs for the seed-only null device and two-step approval.
- `V2__seed_rbac_and_rules.sql` seeds 10 permissions, 5 roles (5/7/5/4/10 grants), two inactive system users and the 5 initial rules, each with one ACTIVE v1. Foreign keys are looked up by code or email.
- There is one JPA entity, one repository and the enums for each table. Hibernate runs with `ddl-auto: validate` and accepts the migrated schema.
- A shared Testcontainers Postgres (16.6-alpine) backs the new `SchemaMigrationTests` and `PersistenceRepositoryTests` and the two existing tests. All 10 tests pass.
- Draft PR #26 is open against `develop`.

## Changes
- `pom.xml`: added `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `postgresql` (runtime), and the test-scope `spring-boot-testcontainers`, `testcontainers-junit-jupiter` and `testcontainers-postgresql`. No versions.
- `src/main/resources/application.yml`: added JPA `ddl-auto: validate`, `open-in-view: false` and `hibernate.jdbc.time_zone: UTC`. There are no datasource keys: a comment says that Boot's relaxed binding reads `SPRING_DATASOURCE_URL/USERNAME/PASSWORD` from the environment.
- `src/main/resources/db/migration/V1__schema.sql`: the 15 tables with model.md types and lengths, `uuid ... DEFAULT gen_random_uuid()` ids, the nullability of spec requirement 5, the defaults of requirement 4, the uniques and indexes of requirements 6 and 7, and the CHECKs of requirements 8 and 9.
- `src/main/resources/db/migration/V2__seed_rbac_and_rules.sql`: the seed data of spec requirements 10 to 13.
- `src/main/java/com/monedasegura/decision/{rbac,customer,transaction,decision,model,rule,cases}/`: 15 entities, 15 `<Entity>Repository` interfaces (with `findByIdempotencyKey` on Transaction and SessionEvent, `findByCode` on Rule and `findByEmail` on AppUser) and the 15 enums in their owning packages.
  - Ids use `GenerationType.UUID`.
  - FKs are LAZY `@ManyToOne` (`@OneToOne` for `FraudCase.decision`). The five nullable FKs are `optional = true`.
  - jsonb maps as `Map<String, Object>` with `@JdbcTypeCode(SqlTypes.JSON)`, `char(n)` with `@JdbcTypeCode(SqlTypes.CHAR)`, and `inet` with `@ColumnTransformer(read = "host(ip_address)", write = "?::inet")`.
  - `created_at` and `assigned_at` use `@CreationTimestamp`.
- `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java`: a `@TestConfiguration(proxyBeanMethods = false)` with a `@Bean @ServiceConnection PostgreSQLContainer` built from `postgres:16.6-alpine`.
- `DecisionServiceApplicationTests`, `HealthEndpointTests`: added `@Import(TestcontainersConfiguration.class)`. The assertions are unchanged.
- `SchemaMigrationTests` (new): checks the tables, the RBAC counts, the seed rules and the rejected self-approval through `JdbcTemplate`.
- `PersistenceRepositoryTests` (new): `@SpringBootTest @Transactional` tests that save, flush, clear and reload, plus a duplicate idempotency key test.
- `AGENTS.md`: added a migrations bullet under "Rules for this repo" and noted under "Commands" that tests need Docker. `README.md`: the "Run" section now says that tests need Docker and that `spring-boot:run` needs the `SPRING_DATASOURCE_*` variables or the compose stack.

## Acceptance criteria
1. [x] Flyway applies V1 and V2 on an empty Testcontainers Postgres and Hibernate `validate` accepts every entity. `./mvnw -B verify` printed BUILD SUCCESS, and the log shows `Migrating schema "public" to version "1 - schema"`, then `"2 - seed rbac and rules"`, then `Successfully applied 2 migrations ... now at version v2`. It shows no schema-validation error.
2. [x] `SchemaMigrationTests.createsTheFifteenTables` and `seedsTheRbacCatalog` assert the 15 tables in `information_schema.tables` (schema public), 10 permissions, 5 roles and the per-role counts ANALYST 5, RISK_LEAD 7, DATA_SCIENTIST 5, AUDITOR 4, ADMIN 10. Result: `Tests run: 4, Failures: 0, Errors: 0 -- in SchemaMigrationTests`.
3. [x] `seedsTheInitialRulesWithOneApprovedActiveVersion` checks that the 5 codes exist and that each has exactly one version, with `status = ACTIVE`, `version = 1` and `approved_by_id <> created_by_id`. `rejectsARuleVersionApprovedByItsAuthor` inserts a version 2 with `approved_by_id = created_by_id` and asserts a `DataIntegrityViolationException`. Both pass.
4. [x] `PersistenceRepositoryTests` passes (`Tests run: 4, Failures: 0, Errors: 0`):
   - A Transaction with a device reloads with the same device id, `BigDecimal` amount 3500000.50, its enums and the microsecond-precision `occurredAt`.
   - A Decision reloads with a non-empty `featuresJson` holding its entries.
   - A SessionEvent with `ipAddress = "203.0.113.7"` reads back as `"203.0.113.7"`.
   - A second Transaction with the same idempotency key throws `DataIntegrityViolationException` on `saveAndFlush`. The log shows `violates unique constraint "transaction_idempotency_key_key"`.
5. [x] `HealthEndpointTests` (200 with `"status":"UP"` at `/api/v1/actuator/health`) and `DecisionServiceApplicationTests` both pass, and both import `TestcontainersConfiguration`.
6. [x] `docker build -q -t monedasegura/decision-service:ci .` exited with 0 (image `sha256:561280b5...`).
7. [x] `application.yml` contains `ddl-auto: validate`, `open-in-view: false` and `time_zone: UTC`, and holds no datasource URL, user or password. I checked this by reading the file.
8. [x] `V1__schema.sql` contains `CHECK (device_id IS NOT NULL OR source = 'SEED_DATASET')`, `CHECK (approved_by_id IS NULL OR approved_by_id <> created_by_id)` and `rejection_reason text`. I checked this by reading the file.
9. [x] The `AGENTS.md` bullet and Commands note and the `README.md` Run note are present (commit `5cb5bb5`).

## Validation
- `./mvnw -B verify` (after the code changes): passed, 10 tests, 0 failures.
- `bash <main checkout>/factory/checks.sh` from the worktree, on the committed tree: passed, BUILD SUCCESS, 10 tests.
- `docker build -q -t monedasegura/decision-service:ci .`: passed.
- No formatter or linter is configured in the repo, so none was run.

## Log
### Round 1
- I implemented spec.md from scratch: dependencies, configuration, V1 and V2, entities, repositories and enums, the Testcontainers configuration, the two new test classes, and the doc updates.
- I left the datasource keys out of `application.yml`, which the spec allows, because an unresolved `${...}` placeholder would break binding in tests that use `@ServiceConnection`.
- I added `@CreationTimestamp` on `created_at` and `assigned_at` so that inserts made through JPA satisfy NOT NULL. `first_seen_at` stays an explicit field.
- Commits: `47c87ea`, `b946afb`, `dc7941b`, `b0f467a`, `5cb5bb5`. I pushed `factory/001-add-the-postgres-schema` and opened draft PR https://github.com/nickkmm/monedasegura-decision-service/pull/26.
