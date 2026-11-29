GATE: PASS
COMMIT: 155e4cbf056f51323832f857b4ab6d1386a281c8

## Summary
- checks.sh passed in 98s
- Protected paths: none changed
- Commit 155e4cb

## Protected paths
None changed.

## checks.sh
Exit 0 in 98s. Last 80 lines of checks.log:

```
2026-11-29T00:29:08.075-05:00  INFO 4844 --- [decision-service] [           main] c.m.d.rbac.UserAdminControllerTests      : No active profile set, falling back to 1 default profile: "default"
2026-11-29T00:29:08.363-05:00  INFO 4844 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-11-29T00:29:08.393-05:00  INFO 4844 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 27 ms. Found 15 JPA repository interfaces.
2026-11-29T00:29:08.496-05:00  INFO 4844 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Creating container for image: postgres:16.6-alpine
2026-11-29T00:29:08.706-05:00  INFO 4844 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine is starting: 545b77b6696b1f51e41f608fdbf982f2571aedc11ad6211b38866b3043ecb438
2026-11-29T00:29:32.925-05:00  INFO 4844 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine started in PT24.4288654S
2026-11-29T00:29:32.925-05:00  INFO 4844 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container is started (JDBC URL: jdbc:postgresql://localhost:64343/test?loggerLevel=OFF)
2026-11-29T00:29:33.061-05:00  INFO 4844 --- [decision-service] [           main] org.flywaydb.core.FlywayExecutor         : Database: jdbc:postgresql://localhost:64343/test?loggerLevel=OFF (PostgreSQL 16.6)
2026-11-29T00:29:33.083-05:00  INFO 4844 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Schema history table "public"."flyway_schema_history" does not exist yet
2026-11-29T00:29:33.084-05:00  INFO 4844 --- [decision-service] [           main] o.f.core.internal.command.DbValidate     : Successfully validated 2 migrations (execution time 00:00.005s)
2026-11-29T00:29:33.095-05:00  INFO 4844 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
2026-11-29T00:29:33.130-05:00  INFO 4844 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
2026-11-29T00:29:33.137-05:00  INFO 4844 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - schema"
2026-11-29T00:29:33.252-05:00  INFO 4844 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - seed rbac and rules"
2026-11-29T00:29:33.279-05:00  INFO 4844 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Successfully applied 2 migrations to schema "public", now at version v2 (execution time 00:00.123s)
2026-11-29T00:29:33.301-05:00  INFO 4844 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-29T00:29:33.324-05:00  INFO 4844 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-29T00:29:33.325-05:00  INFO 4844 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-4 - Starting...
2026-11-29T00:29:33.337-05:00  INFO 4844 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-4 - Added connection org.postgresql.jdbc.PgConnection@4a70e212
2026-11-29T00:29:33.337-05:00  INFO 4844 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-4 - Start completed.
2026-11-29T00:29:33.346-05:00  INFO 4844 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:64343/test?loggerLevel=OFF]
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
2026-11-29T00:29:33.470-05:00  INFO 4844 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-29T00:29:33.499-05:00  INFO 4844 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T00:29:33.924-05:00  INFO 4844 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-29T00:29:33.924-05:00  INFO 4844 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-29T00:29:33.930-05:00  INFO 4844 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-29T00:29:33.939-05:00  INFO 4844 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 15 ms
2026-11-29T00:29:33.968-05:00  INFO 4844 --- [decision-service] [           main] c.m.d.rbac.UserAdminControllerTests      : Started UserAdminControllerTests in 25.912 seconds (process running for 80.676)
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 28.36 s -- in com.monedasegura.decision.rbac.UserAdminControllerTests
[INFO] Running com.monedasegura.decision.SchemaMigrationTests
2026-11-29T00:29:36.406-05:00  INFO 4844 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T00:29:36.412-05:00  INFO 4844 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
2026-11-29T00:29:36.414-05:00  INFO 4844 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T00:29:36.423-05:00  INFO 4844 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.071 s -- in com.monedasegura.decision.SchemaMigrationTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-29T00:29:36.513-05:00  WARN 4844 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-29T00:29:36.520-05:00  WARN 4844 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.043 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T00:29:36.526-05:00  INFO 4844 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T00:29:36.547-05:00  INFO 4844 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T00:29:36.549-05:00  INFO 4844 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T00:29:36.553-05:00  INFO 4844 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.777 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T00:29:37.302-05:00  INFO 4844 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T00:29:37.310-05:00  INFO 4844 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T00:29:37.311-05:00  INFO 4844 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T00:29:37.320-05:00  INFO 4844 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.277 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 64, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\007-add-user-and-role\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\007-add-user-and-role\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  01:34 min
[INFO] Finished at: 2026-11-29T00:29:43-05:00
[INFO] ------------------------------------------------------------------------
```
