GATE: FAIL
COMMIT: 49c99a86e1d813807eec66fafc7457a271e3fc97

## Summary
- checks.sh failed with exit 1 in 76s
- Protected paths: none changed
- Commit 49c99a8

## Protected paths
None changed.

## checks.sh
Exit 1 in 76s. Last 80 lines of checks.log:

```
	Maximum pool size: undefined/unknown
2026-11-28T22:54:00.870-05:00  INFO 3976 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-28T22:54:00.901-05:00  INFO 3976 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-28T22:54:01.382-05:00  INFO 3976 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-28T22:54:01.382-05:00  INFO 3976 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-28T22:54:01.387-05:00  INFO 3976 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-28T22:54:01.392-05:00  INFO 3976 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 10 ms
2026-11-28T22:54:01.425-05:00  INFO 3976 --- [decision-service] [           main] c.m.decision.rbac.AuthControllerTests    : Started AuthControllerTests in 6.94 seconds (process running for 54.549)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 7.986 s -- in com.monedasegura.decision.rbac.AuthControllerTests
[INFO] Running com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:54:02.403-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:02.409-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:54:02.410-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:02.416-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:54:02.857-05:00  INFO 3976 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 6
2026-11-28T22:54:03.297-05:00  INFO 3976 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 0
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.901 s -- in com.monedasegura.decision.rbac.DemoUserSeederTests
[INFO] Running com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:54:03.305-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:03.312-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:54:03.313-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:03.319-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.409 s -- in com.monedasegura.decision.rbac.MeControllerTests
[INFO] Running com.monedasegura.decision.rule.ActiveRuleCacheTests
2026-11-28T22:54:03.716-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rule.ActiveRuleCacheTests]: ActiveRuleCacheTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:03.743-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rule.ActiveRuleCacheTests
2026-11-28T22:54:03.744-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rule.ActiveRuleCacheTests]: ActiveRuleCacheTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:03.750-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rule.ActiveRuleCacheTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.108 s -- in com.monedasegura.decision.rule.ActiveRuleCacheTests
[INFO] Running com.monedasegura.decision.rule.ConditionValidatorTests
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.021 s -- in com.monedasegura.decision.rule.ConditionValidatorTests
[INFO] Running com.monedasegura.decision.rule.RuleEvaluatorTests
[INFO] Tests run: 34, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.099 s -- in com.monedasegura.decision.rule.RuleEvaluatorTests
[INFO] Running com.monedasegura.decision.rule.SeverityTests
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.monedasegura.decision.rule.SeverityTests
[INFO] Running com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:54:03.953-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:03.963-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:54:03.964-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:03.970-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.071 s -- in com.monedasegura.decision.SchemaMigrationTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-28T22:54:04.067-05:00  WARN 3976 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-28T22:54:04.073-05:00  WARN 3976 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.049 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:54:04.078-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:04.099-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:54:04.100-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:04.107-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.997 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:54:06.074-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:06.080-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:54:06.081-05:00  INFO 3976 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:54:06.084-05:00  INFO 3976 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.198 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 103, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] ------------------------------------------------------------------------
[ERROR] BUILD FAILURE
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  01:11 min
[INFO] Finished at: 2026-11-28T22:54:13-05:00
[INFO] ------------------------------------------------------------------------
[ERROR] Failed to execute goal org.springframework.boot:spring-boot-maven-plugin:4.1.2:repackage (repackage) on project decision-service: Execution repackage of goal org.springframework.boot:spring-boot-maven-plugin:4.1.2:repackage failed: Unable to rename 'C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar' to 'C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar.original' -> [Help 1]
[ERROR] 
[ERROR] To see the full stack trace of the errors, re-run Maven with the -e switch.
[ERROR] Re-run Maven using the -X switch to enable full debug logging.
[ERROR] 
[ERROR] For more information about the errors and possible solutions, please read the following articles:
[ERROR] [Help 1] http://cwiki.apache.org/confluence/display/MAVEN/PluginExecutionException
```
