GATE: FAIL
COMMIT: 946492ce81c1f99318896d98ed884abe7e73a446

## Summary
- checks.sh failed with exit 1 in 265s
- Protected paths: none changed
- Commit 946492c

## Protected paths
None changed.

## checks.sh
Exit 1 in 265s. Last 80 lines of checks.log:

```
 :: Spring Boot ::                (v4.1.2)

2026-11-29T14:22:35.707-05:00  INFO 2616 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Starting TransactionIngestionTests using Java 21.0.13.1 with PID 2616 (started by nicol in C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\011-implement-post-session-events)
2026-11-29T14:22:35.707-05:00  INFO 2616 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : No active profile set, falling back to 1 default profile: "default"
2026-11-29T14:22:36.186-05:00  INFO 2616 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-11-29T14:22:36.295-05:00  INFO 2616 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 106 ms. Found 15 JPA repository interfaces.
2026-11-29T14:22:36.412-05:00  INFO 2616 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Creating container for image: postgres:16.6-alpine
2026-11-29T14:22:39.907-05:00  INFO 2616 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine is starting: 59ecb7109d839f521db07c472720b2b6e924140d7965dacd85cfbdb2635bd1b4
2026-11-29T14:23:20.896-05:00  INFO 2616 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine started in PT44.4834926S
2026-11-29T14:23:20.896-05:00  INFO 2616 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container is started (JDBC URL: jdbc:postgresql://localhost:63743/test?loggerLevel=OFF)
2026-11-29T14:23:21.020-05:00  INFO 2616 --- [decision-service] [           main] org.flywaydb.core.FlywayExecutor         : Database: jdbc:postgresql://localhost:63743/test?loggerLevel=OFF (PostgreSQL 16.6)
2026-11-29T14:23:21.041-05:00  INFO 2616 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Schema history table "public"."flyway_schema_history" does not exist yet
2026-11-29T14:23:21.042-05:00  INFO 2616 --- [decision-service] [           main] o.f.core.internal.command.DbValidate     : Successfully validated 2 migrations (execution time 00:00.005s)
2026-11-29T14:23:21.055-05:00  INFO 2616 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
2026-11-29T14:23:21.086-05:00  INFO 2616 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
2026-11-29T14:23:21.093-05:00  INFO 2616 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - schema"
2026-11-29T14:23:21.503-05:00  INFO 2616 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - seed rbac and rules"
2026-11-29T14:23:21.528-05:00  INFO 2616 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Successfully applied 2 migrations to schema "public", now at version v2 (execution time 00:00.417s)
2026-11-29T14:23:21.548-05:00  INFO 2616 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-29T14:23:21.571-05:00  INFO 2616 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-29T14:23:21.572-05:00  INFO 2616 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-9 - Starting...
2026-11-29T14:23:21.582-05:00  INFO 2616 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-9 - Added connection org.postgresql.jdbc.PgConnection@2fba18e9
2026-11-29T14:23:21.582-05:00  INFO 2616 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-9 - Start completed.
2026-11-29T14:23:21.588-05:00  INFO 2616 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:63743/test?loggerLevel=OFF]
	Database driver: PostgreSQL JDBC Driver
	Database dialect: PostgreSQLDialect
	Database version: 16.6
	Default catalog/schema: test/public
	Autocommit mode: undefined/unknown
	Isolation level: READ_COMMITTED [default READ_COMMITTED]
	JDBC fetch size: none
	Pool: DataSourceConnectionProvider
	Minimum pool size: undefined/unknown
	Maximum pool size: undefined/unknown
2026-11-29T14:23:21.714-05:00  INFO 2616 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-29T14:23:21.758-05:00  INFO 2616 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T14:23:22.230-05:00  INFO 2616 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-29T14:23:22.230-05:00  INFO 2616 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-29T14:23:22.235-05:00  INFO 2616 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-29T14:23:22.244-05:00  INFO 2616 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 14 ms
2026-11-29T14:23:22.268-05:00  INFO 2616 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Started TransactionIngestionTests in 46.591 seconds (process running for 238.013)
2026-11-29T14:23:23.885-05:00  WARN 2616 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction c9e6d913-f8f6-4583-b1cf-b5d18fd3d4df (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 49.02 s -- in com.monedasegura.decision.transaction.TransactionIngestionTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T14:23:24.650-05:00  INFO 2616 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:23:24.668-05:00  INFO 2616 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T14:23:24.670-05:00  INFO 2616 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:23:24.674-05:00  INFO 2616 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.637 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T14:23:25.288-05:00  INFO 2616 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:23:25.294-05:00  INFO 2616 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T14:23:25.295-05:00  INFO 2616 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:23:25.300-05:00  INFO 2616 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.156 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 185, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\011-implement-post-session-events\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] ------------------------------------------------------------------------
[ERROR] BUILD FAILURE
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  04:22 min
[INFO] Finished at: 2026-11-29T14:23:39-05:00
[INFO] ------------------------------------------------------------------------
[ERROR] Failed to execute goal org.springframework.boot:spring-boot-maven-plugin:4.1.2:repackage (repackage) on project decision-service: Execution repackage of goal org.springframework.boot:spring-boot-maven-plugin:4.1.2:repackage failed: Error reading archive file: zip END header not found -> [Help 1]
[ERROR] 
[ERROR] To see the full stack trace of the errors, re-run Maven with the -e switch.
[ERROR] Re-run Maven using the -X switch to enable full debug logging.
[ERROR] 
[ERROR] For more information about the errors and possible solutions, please read the following articles:
[ERROR] [Help 1] http://cwiki.apache.org/confluence/display/MAVEN/PluginExecutionException
```
