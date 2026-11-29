GATE: FAIL
COMMIT: 49c99a86e1d813807eec66fafc7457a271e3fc97

## Summary
- checks.sh failed with exit 1 in 86s
- Protected paths: none changed
- Commit 49c99a8

## Protected paths
None changed.

## checks.sh
Exit 1 in 86s. Last 80 lines of checks.log:

```
2026-11-28T22:57:08.286-05:00  INFO 20668 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-28T22:57:08.314-05:00  INFO 20668 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-28T22:57:08.789-05:00  INFO 20668 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-28T22:57:08.789-05:00  INFO 20668 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-28T22:57:08.794-05:00  INFO 20668 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-28T22:57:08.802-05:00  INFO 20668 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 13 ms
2026-11-28T22:57:08.842-05:00  INFO 20668 --- [decision-service] [           main] c.m.decision.rbac.AuthControllerTests    : Started AuthControllerTests in 28.327 seconds (process running for 69.381)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 29.32 s -- in com.monedasegura.decision.rbac.AuthControllerTests
[INFO] Running com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:57:09.797-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:09.804-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:57:09.804-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:09.810-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:57:10.229-05:00  INFO 20668 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 6
2026-11-28T22:57:10.625-05:00  INFO 20668 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 0
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.832 s -- in com.monedasegura.decision.rbac.DemoUserSeederTests
[INFO] Running com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:57:10.630-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:10.635-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:57:10.636-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:10.641-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.367 s -- in com.monedasegura.decision.rbac.MeControllerTests
[INFO] Running com.monedasegura.decision.rule.ActiveRuleCacheTests
2026-11-28T22:57:10.999-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rule.ActiveRuleCacheTests]: ActiveRuleCacheTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:11.025-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rule.ActiveRuleCacheTests
2026-11-28T22:57:11.026-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rule.ActiveRuleCacheTests]: ActiveRuleCacheTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:11.032-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rule.ActiveRuleCacheTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.104 s -- in com.monedasegura.decision.rule.ActiveRuleCacheTests
[INFO] Running com.monedasegura.decision.rule.ConditionValidatorTests
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.025 s -- in com.monedasegura.decision.rule.ConditionValidatorTests
[INFO] Running com.monedasegura.decision.rule.RuleEvaluatorTests
[INFO] Tests run: 34, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.119 s -- in com.monedasegura.decision.rule.RuleEvaluatorTests
[INFO] Running com.monedasegura.decision.rule.SeverityTests
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.monedasegura.decision.rule.SeverityTests
[INFO] Running com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:57:11.256-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:11.265-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:57:11.266-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:11.272-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.074 s -- in com.monedasegura.decision.SchemaMigrationTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-28T22:57:11.376-05:00  WARN 20668 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-28T22:57:11.384-05:00  WARN 20668 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.052 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:57:11.387-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:11.416-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:57:11.417-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:11.423-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.744 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:57:12.131-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:12.136-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:57:12.137-05:00  INFO 20668 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:57:12.142-05:00  INFO 20668 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.211 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 103, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] ------------------------------------------------------------------------
[ERROR] BUILD FAILURE
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  01:22 min
[INFO] Finished at: 2026-11-28T22:57:16-05:00
[INFO] ------------------------------------------------------------------------
[ERROR] Failed to execute goal org.springframework.boot:spring-boot-maven-plugin:4.1.2:repackage (repackage) on project decision-service: Execution repackage of goal org.springframework.boot:spring-boot-maven-plugin:4.1.2:repackage failed: Unable to rename 'C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar' to 'C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar.original' -> [Help 1]
[ERROR] 
[ERROR] To see the full stack trace of the errors, re-run Maven with the -e switch.
[ERROR] Re-run Maven using the -X switch to enable full debug logging.
[ERROR] 
[ERROR] For more information about the errors and possible solutions, please read the following articles:
[ERROR] [Help 1] http://cwiki.apache.org/confluence/display/MAVEN/PluginExecutionException
```
