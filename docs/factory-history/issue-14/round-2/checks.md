GATE: PASS
COMMIT: 7a1aa34a4758d813d35d24ad802a61ace0d7d917

## Summary
- checks.sh passed in 81s
- Protected paths: none changed
- Commit 7a1aa34

## Protected paths
None changed.

## checks.sh
Exit 0 in 81s. Last 80 lines of checks.log:

```
2026-11-29T01:16:18.119-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction e7dd787d-68ac-433e-a477-aba2807f0578 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:16:18.122-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8063290d-d13a-4d39-9433-00eb10b0e7b0 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:16:18.124-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 37a461fc-513f-449f-8fe7-aad81cdbdc4a (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:16:18.126-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 1a2c979b-7cf4-4dc1-bf79-189725ce237d (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:16:18.128-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ff090633-365c-430d-88bb-40bec221f5f6 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.130-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 098aad74-df87-4305-ba3f-b96354223029 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.131-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f9fc1cef-44d2-40a3-a3ca-21389445b542 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.133-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 6f10f067-6e41-4982-9444-c29aa21a7dc0 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.138-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 2e784486-52a4-4961-a785-d0c14aebe4da (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.150-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 5b798741-96e7-45de-a172-14cc273a6acb (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.331-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction d4856fd2-f18a-4bfa-85e1-b5364b1cf6b3 (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:16:18.343-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction d84f4aa4-ba17-4ff1-9d02-3249bed16f5f (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.347-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 219f8af8-d386-4c8c-9985-afbead804d66 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.349-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 859ccd46-8444-4d9f-a94a-e3557b614c4f (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.353-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 10dcd821-b3a3-4799-a816-6873bae9a7c7 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.357-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 4b6536b1-c601-4e26-99d1-92f1a2c32cfd (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.360-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 3db6e3d9-cfd8-43e0-be84-d0d0a2d8a3e7 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.364-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 10a334a1-ec6f-4f8a-8748-32a2c218b068 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.368-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 5fdfb46f-a753-4d83-8e6b-c24fafefc321 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.372-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 0b439ecf-443a-4c7a-9760-e9345f82a0b1 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.375-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 460ba9c9-585d-480a-b1f8-3438553c3d44 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:16:18.388-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 2236914b-05c9-40c9-92e1-51e7ad5e5f09 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.392-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8adc4e56-3743-4e9b-8e26-7da5595bef5d (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.395-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 75ae166e-e250-41a2-90fd-135a3233a989 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.397-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 451d8602-5aa5-4d9e-a2bb-bbb251ae177f (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.399-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 86c97d8b-606a-4f52-89ca-9daea7052a3c (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.402-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f5ea6da0-1fb0-4e9e-b03b-795191b8c3e8 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.404-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction bac8817a-bded-47fe-8f41-d0fe8309a314 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.407-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction d13f6e3a-d974-458b-b313-5770679655c6 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.409-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction fb6581f0-e4c2-44d1-b2fa-1936e039354d (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.411-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction c570a93c-e50b-46aa-bca1-73b05fce859a (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:16:18.843-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 66407cc4-1ee1-4cbd-9fd9-9a5992658382 with status 400
2026-11-29T01:16:18.846-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 52f367df-19c8-4610-8dd4-2a1ec18c758b with status 400
2026-11-29T01:16:18.848-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 07e88823-414c-408f-a451-3cc7ada9b9f1 with status 400
2026-11-29T01:16:18.849-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 28baaabf-5923-45bb-834f-8fc810a1afbb with status 400
2026-11-29T01:16:18.850-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction decd39eb-07ce-45ef-ab47-fd1d7718a8c8 with status 400
2026-11-29T01:16:18.852-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 3800d6d3-1f0e-481a-a146-76319513d85f with status 400
2026-11-29T01:16:18.854-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 43e03db4-bbae-441c-ae3f-c777f8dca52f with status 400
2026-11-29T01:16:18.856-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 1765041e-6375-4a38-a28c-bb051fce1b46 with status 400
2026-11-29T01:16:18.857-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 740c95c1-1686-4678-a4c5-3e27eac9063d with status 400
2026-11-29T01:16:18.859-05:00 ERROR 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 54dcdd4b-f597-49fa-b5cc-4b6113e5c2ff with status 400
2026-11-29T01:16:18.868-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 1d3f02a5-8405-4b4b-9b26-953829b1b984 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:16:19.040-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 5b549d6e-0983-4c0a-a4e7-fd9451cbe4b5 (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:16:19.058-05:00  WARN 25356 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction df98d2a7-3373-42bc-a581-0e22ac621c78 (ERROR): org.springframework.web.client.ResourceAccessException
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.030 s -- in com.monedasegura.decision.scoring.ScoringClientTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-29T01:16:19.092-05:00  WARN 25356 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-29T01:16:19.097-05:00  WARN 25356 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.037 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:16:19.100-05:00  INFO 25356 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:16:19.119-05:00  INFO 25356 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:16:19.121-05:00  INFO 25356 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:16:19.127-05:00  INFO 25356 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.683 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:16:19.784-05:00  INFO 25356 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:16:19.790-05:00  INFO 25356 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:16:19.790-05:00  INFO 25356 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:16:19.794-05:00  INFO 25356 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.161 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 135, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  01:18 min
[INFO] Finished at: 2026-11-29T01:16:24-05:00
[INFO] ------------------------------------------------------------------------
```
