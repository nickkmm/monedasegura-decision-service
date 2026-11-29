GATE: PASS
COMMIT: 8349efd48f268eb20723d3e0fcd09dbe0e101591

## Summary
- checks.sh passed in 47s
- Protected paths: none changed
- Commit 8349efd

## Protected paths
None changed.

## checks.sh
Exit 0 in 47s. Last 80 lines of checks.log:

```
2026-11-28T22:55:47.725-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8377798f-f7fe-400f-b904-1f4e44fe8448 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-28T22:55:47.727-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction fe8797b5-d74b-443c-8bba-11ae78a9338f (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-28T22:55:47.729-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 0a4b87d6-f0c8-4192-bdf9-c27ed35971f1 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-28T22:55:47.731-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8a8a0ab8-e196-4d4e-b5ba-7d74a863d9bd (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-28T22:55:47.734-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction bf464d1b-57bd-4859-a1c8-e40443db861b (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:47.737-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 3f8e2458-39db-450e-b209-9e7b4ad30849 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:47.739-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction fb370256-2cd0-4927-bbe8-3c8374573f1e (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:47.741-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 2a228dd5-aba6-44b3-b61a-8ebd8ca8e60c (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:47.747-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ef3472db-9fb2-4c4f-8208-cac42dfd2658 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:47.761-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 78a3df0a-f429-4387-82be-8868defb6132 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:47.945-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 504e3653-51b7-43bc-ada9-0154bdd14f2d (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-28T22:55:47.958-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 62336323-fa54-494d-a67e-2760948a146a (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.961-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8891a470-684d-4824-861d-57e0071ca6f1 (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.965-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 0be68fc3-ed4f-4726-a356-aa09543ec149 (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.968-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction e65a9a7c-11f8-4827-852d-201c8d822abd (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.971-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 1dcc5754-afba-468b-a61f-1c862094fc36 (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.976-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction cd43829e-b7d8-4b4c-8ea1-b26b26b510ea (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.979-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 387fd5de-0551-46a3-9996-cb5c483e2572 (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.983-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 74dff378-a72b-4bd8-9d7e-d01e7a6e9c9a (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.987-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 0c170daa-86ba-4672-a470-99b0833143e1 (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:47.990-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 659560c8-e245-4742-82f7-3de64400889d (ERROR): org.springframework.web.client.RestClientException
2026-11-28T22:55:48.002-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ab8bc53e-ac8b-4e0a-8e80-50ade58ce75b (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.004-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 480db3fe-721f-430b-a222-769af23a5a17 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.007-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction de3a31cd-d7e2-447c-81c3-840690b59185 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.009-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 00f63fa9-68be-4a26-a0b6-5e18e6b4c725 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.012-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 08308abb-331b-4d89-86ef-31d9f852a6a6 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.015-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction c84f0a2c-66e9-4fa0-9273-f2336cbfd89e (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.018-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction a0880935-9e63-4ac8-9264-6de5cec0ea76 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.021-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 02be0cc1-38d0-4565-a4c9-edb36ec17f92 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.024-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 9b8ec08f-ae80-43d3-88a0-63978be5cf56 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.027-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction a10ab955-9b0a-426d-b234-e76f0c24c6ff (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-28T22:55:48.469-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 8899855d-8261-4e68-b1da-fa5136bc587d with status 400
2026-11-28T22:55:48.474-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction dfeb969e-58a8-4a6e-973e-b6ab303de85b with status 400
2026-11-28T22:55:48.479-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction c23db617-5a43-46be-82f5-acdf9420f0f7 with status 400
2026-11-28T22:55:48.483-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 886e21ed-3533-4d33-bdab-99148c4bd7b3 with status 400
2026-11-28T22:55:48.488-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 6af8fb0d-210f-481b-a2c0-9340bc03f15c with status 400
2026-11-28T22:55:48.493-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 80e2b44d-4b0c-4504-97e5-99ffde78ccdb with status 400
2026-11-28T22:55:48.498-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 365f7753-a9e3-46b6-b191-8b6301bb8938 with status 400
2026-11-28T22:55:48.502-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 79a5eecf-2ed1-404c-9736-79e59f25b69a with status 400
2026-11-28T22:55:48.507-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction cbd65ebe-6151-4538-a078-2a9fa99d88bc with status 400
2026-11-28T22:55:48.513-05:00 ERROR 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction baaccf2c-56c3-432a-8c49-27fc0b301124 with status 400
2026-11-28T22:55:48.539-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 7477e02c-48e7-4948-b2ef-08d16c366fce (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-28T22:55:48.705-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 42786bdd-e4b5-42ff-bb36-69d524fbbb04 (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-28T22:55:48.747-05:00  WARN 3240 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 4856a228-307d-42d7-aa50-8fc72810533f (ERROR): org.springframework.web.client.ResourceAccessException
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.135 s -- in com.monedasegura.decision.scoring.ScoringClientTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-28T22:55:48.814-05:00  WARN 3240 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-28T22:55:48.822-05:00  WARN 3240 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.070 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:55:48.836-05:00  INFO 3240 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:55:48.902-05:00  INFO 3240 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:55:48.903-05:00  INFO 3240 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:55:48.918-05:00  INFO 3240 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.907 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:55:49.742-05:00  INFO 3240 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:55:49.750-05:00  INFO 3240 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:55:49.751-05:00  INFO 3240 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:55:49.756-05:00  INFO 3240 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.227 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 63, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\005-add-the-scoring-service\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\005-add-the-scoring-service\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\005-add-the-scoring-service\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  43.373 s
[INFO] Finished at: 2026-11-28T22:55:54-05:00
[INFO] ------------------------------------------------------------------------
```
