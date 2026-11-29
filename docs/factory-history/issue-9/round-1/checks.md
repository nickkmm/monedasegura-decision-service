GATE: PASS
COMMIT: b391a56e4bd301f6a0de14bf93868f3003b3e420

## Summary
- checks.sh passed in 42s
- Protected paths: none changed
- Commit b391a56

## Protected paths
None changed.

## checks.sh
Exit 0 in 42s. Last 80 lines of checks.log:

```
2026-11-28T21:44:38.962-05:00  INFO 25552 --- [decision-service] [           main] c.m.decision.HealthEndpointTests         : Starting HealthEndpointTests using Java 21.0.13.1 with PID 25552 (started by nicol in C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\003-compute-the-feature-vector)
2026-11-28T21:44:38.964-05:00  INFO 25552 --- [decision-service] [           main] c.m.decision.HealthEndpointTests         : No active profile set, falling back to 1 default profile: "default"
2026-11-28T21:44:39.228-05:00  INFO 25552 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-11-28T21:44:39.264-05:00  INFO 25552 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 33 ms. Found 15 JPA repository interfaces.
2026-11-28T21:44:39.594-05:00  INFO 25552 --- [decision-service] [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat initialized with port 0 (http)
2026-11-28T21:44:39.610-05:00  INFO 25552 --- [decision-service] [           main] o.apache.catalina.core.StandardService   : Starting service [Tomcat]
2026-11-28T21:44:39.610-05:00  INFO 25552 --- [decision-service] [           main] o.apache.catalina.core.StandardEngine    : Starting Servlet engine: [Apache Tomcat/11.0.27]
2026-11-28T21:44:39.681-05:00  INFO 25552 --- [decision-service] [           main] b.w.c.s.WebApplicationContextInitializer : Root WebApplicationContext: initialization completed in 715 ms
2026-11-28T21:44:39.781-05:00  INFO 25552 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Creating container for image: postgres:16.6-alpine
2026-11-28T21:44:39.953-05:00  INFO 25552 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine is starting: 0be19888a15def39152333e2eba3e0ccd70b2768ea3cea4d608908e37b1819c5
2026-11-28T21:44:48.617-05:00  INFO 25552 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine started in PT8.8361018S
2026-11-28T21:44:48.617-05:00  INFO 25552 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container is started (JDBC URL: jdbc:postgresql://localhost:59474/test?loggerLevel=OFF)
2026-11-28T21:44:48.726-05:00  INFO 25552 --- [decision-service] [           main] org.flywaydb.core.FlywayExecutor         : Database: jdbc:postgresql://localhost:59474/test?loggerLevel=OFF (PostgreSQL 16.6)
2026-11-28T21:44:48.746-05:00  INFO 25552 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Schema history table "public"."flyway_schema_history" does not exist yet
2026-11-28T21:44:48.747-05:00  INFO 25552 --- [decision-service] [           main] o.f.core.internal.command.DbValidate     : Successfully validated 2 migrations (execution time 00:00.006s)
2026-11-28T21:44:48.758-05:00  INFO 25552 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
2026-11-28T21:44:48.786-05:00  INFO 25552 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
2026-11-28T21:44:48.802-05:00  INFO 25552 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - schema"
2026-11-28T21:44:48.895-05:00  INFO 25552 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - seed rbac and rules"
2026-11-28T21:44:48.916-05:00  INFO 25552 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Successfully applied 2 migrations to schema "public", now at version v2 (execution time 00:00.093s)
2026-11-28T21:44:48.936-05:00  INFO 25552 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-28T21:44:48.964-05:00  INFO 25552 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-28T21:44:48.965-05:00  INFO 25552 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Starting...
2026-11-28T21:44:48.979-05:00  INFO 25552 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-2 - Added connection org.postgresql.jdbc.PgConnection@6232025
2026-11-28T21:44:48.979-05:00  INFO 25552 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Start completed.
2026-11-28T21:44:48.987-05:00  INFO 25552 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:59474/test?loggerLevel=OFF]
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
2026-11-28T21:44:49.133-05:00  INFO 25552 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-28T21:44:49.164-05:00  INFO 25552 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-28T21:44:49.390-05:00  INFO 25552 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-28T21:44:49.422-05:00  INFO 25552 --- [decision-service] [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 59633 (http) with context path '/api/v1'
2026-11-28T21:44:49.427-05:00  INFO 25552 --- [decision-service] [           main] c.m.decision.HealthEndpointTests         : Started HealthEndpointTests in 10.512 seconds (process running for 27.516)
2026-11-28T21:44:49.550-05:00  INFO 25552 --- [decision-service] [o-auto-1-exec-1] o.a.c.c.C.[.[localhost].[/api/v1]        : Initializing Spring DispatcherServlet 'dispatcherServlet'
2026-11-28T21:44:49.552-05:00  INFO 25552 --- [decision-service] [o-auto-1-exec-1] o.s.web.servlet.DispatcherServlet        : Initializing Servlet 'dispatcherServlet'
2026-11-28T21:44:49.552-05:00  INFO 25552 --- [decision-service] [o-auto-1-exec-1] o.s.web.servlet.DispatcherServlet        : Completed initialization in 0 ms
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 10.77 s -- in com.monedasegura.decision.HealthEndpointTests
[INFO] Running com.monedasegura.decision.PersistenceRepositoryTests
2026-11-28T21:44:49.657-05:00  INFO 25552 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.PersistenceRepositoryTests]: PersistenceRepositoryTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:44:49.662-05:00  INFO 25552 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.PersistenceRepositoryTests
2026-11-28T21:44:49.663-05:00  INFO 25552 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.PersistenceRepositoryTests]: PersistenceRepositoryTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:44:49.668-05:00  INFO 25552 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.PersistenceRepositoryTests
2026-11-28T21:44:50.169-05:00  WARN 25552 --- [decision-service] [           main] org.hibernate.orm.jdbc.error             : HHH000247: ErrorCode: 0, SQLState: 23505
2026-11-28T21:44:50.169-05:00  WARN 25552 --- [decision-service] [           main] org.hibernate.orm.jdbc.error             : ERROR: duplicate key value violates unique constraint "transaction_idempotency_key_key"
  Detail: Key (idempotency_key)=(tx-duplicate) already exists.
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.576 s -- in com.monedasegura.decision.PersistenceRepositoryTests
[INFO] Running com.monedasegura.decision.SchemaMigrationTests
2026-11-28T21:44:50.235-05:00  INFO 25552 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:44:50.241-05:00  INFO 25552 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
2026-11-28T21:44:50.242-05:00  INFO 25552 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:44:50.247-05:00  INFO 25552 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.056 s -- in com.monedasegura.decision.SchemaMigrationTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 27, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\003-compute-the-feature-vector\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\003-compute-the-feature-vector\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\003-compute-the-feature-vector\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  37.870 s
[INFO] Finished at: 2026-11-28T21:44:54-05:00
[INFO] ------------------------------------------------------------------------
```
