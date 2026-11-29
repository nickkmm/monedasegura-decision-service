GATE: PASS
COMMIT: 4df3615d8b637d24f289d3a7c3f4c948b638fd9d

## Summary
- checks.sh passed in 236s
- Protected paths: none changed
- Commit 4df3615

## Protected paths
None changed.

## checks.sh
Exit 0 in 236s. Last 80 lines of checks.log:

```
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.1.2)

2026-11-29T14:29:18.753-05:00  INFO 13260 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Starting TransactionIngestionTests using Java 21.0.13.1 with PID 13260 (started by nicol in C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\012-add-the-case-queue)
2026-11-29T14:29:18.753-05:00  INFO 13260 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : No active profile set, falling back to 1 default profile: "default"
2026-11-29T14:29:21.353-05:00  INFO 13260 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-11-29T14:29:21.381-05:00  INFO 13260 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 27 ms. Found 15 JPA repository interfaces.
2026-11-29T14:29:21.442-05:00  INFO 13260 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Creating container for image: postgres:16.6-alpine
2026-11-29T14:29:22.228-05:00  INFO 13260 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine is starting: 3f082c0dac2cf6521ab6ea531777cbf143629c22cae6c8c3d5ce9e8e59a99874
2026-11-29T14:29:46.114-05:00  INFO 13260 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine started in PT24.671535S
2026-11-29T14:29:46.114-05:00  INFO 13260 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container is started (JDBC URL: jdbc:postgresql://localhost:59864/test?loggerLevel=OFF)
2026-11-29T14:29:46.251-05:00  INFO 13260 --- [decision-service] [           main] org.flywaydb.core.FlywayExecutor         : Database: jdbc:postgresql://localhost:59864/test?loggerLevel=OFF (PostgreSQL 16.6)
2026-11-29T14:29:46.275-05:00  INFO 13260 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Schema history table "public"."flyway_schema_history" does not exist yet
2026-11-29T14:29:46.276-05:00  INFO 13260 --- [decision-service] [           main] o.f.core.internal.command.DbValidate     : Successfully validated 2 migrations (execution time 00:00.007s)
2026-11-29T14:29:46.288-05:00  INFO 13260 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
2026-11-29T14:29:46.319-05:00  INFO 13260 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
2026-11-29T14:29:46.326-05:00  INFO 13260 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - schema"
2026-11-29T14:29:46.439-05:00  INFO 13260 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - seed rbac and rules"
2026-11-29T14:29:46.469-05:00  INFO 13260 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Successfully applied 2 migrations to schema "public", now at version v2 (execution time 00:00.121s)
2026-11-29T14:29:46.495-05:00  INFO 13260 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-29T14:29:46.525-05:00  INFO 13260 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-29T14:29:46.526-05:00  INFO 13260 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-9 - Starting...
2026-11-29T14:29:46.542-05:00  INFO 13260 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-9 - Added connection org.postgresql.jdbc.PgConnection@7831da98
2026-11-29T14:29:46.542-05:00  INFO 13260 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-9 - Start completed.
2026-11-29T14:29:46.555-05:00  INFO 13260 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:59864/test?loggerLevel=OFF]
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
2026-11-29T14:29:46.747-05:00  INFO 13260 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-29T14:29:46.798-05:00  INFO 13260 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T14:29:47.390-05:00  INFO 13260 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-29T14:29:47.390-05:00  INFO 13260 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-29T14:29:47.397-05:00  INFO 13260 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-29T14:29:47.406-05:00  INFO 13260 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 16 ms
2026-11-29T14:29:47.449-05:00  INFO 13260 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Started TransactionIngestionTests in 28.726 seconds (process running for 216.218)
2026-11-29T14:29:48.777-05:00  WARN 13260 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 3c2c0df4-c5c1-49ab-9328-0d0cdf479881 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 30.86 s -- in com.monedasegura.decision.transaction.TransactionIngestionTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T14:29:49.520-05:00  INFO 13260 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:29:49.547-05:00  INFO 13260 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T14:29:49.548-05:00  INFO 13260 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:29:49.554-05:00  INFO 13260 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.818 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T14:29:50.339-05:00  INFO 13260 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:29:50.348-05:00  INFO 13260 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T14:29:50.349-05:00  INFO 13260 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:29:50.355-05:00  INFO 13260 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.190 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 197, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\012-add-the-case-queue\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\012-add-the-case-queue\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\012-add-the-case-queue\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  03:53 min
[INFO] Finished at: 2026-11-29T14:30:00-05:00
[INFO] ------------------------------------------------------------------------
```
