GATE: PASS
COMMIT: f76b7d78ac1c139a5f0eb2073afb5a3ff64b756e

## Summary
- checks.sh passed in 133s
- Protected paths: none changed
- Commit f76b7d7

## Protected paths
None changed.

## checks.sh
Exit 0 in 133s. Last 80 lines of checks.log:

```
2026-11-29T01:39:10.715-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction a2220030-604e-4fb8-bc2b-7015e65acd40 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:39:10.718-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction b15e7dc2-b5b2-4009-92f9-04af73bf047e (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:39:10.722-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f537102d-9748-4937-829c-772506818ace (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:10.726-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 2b2b684f-eb7c-4b30-8737-1a4519112bda (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:10.731-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 1664b291-4dbd-4bf6-ad86-eaa15aa5ec9d (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:10.738-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction dff45c43-9967-47f5-ba55-e7a9f2d3fc5f (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:10.750-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 4422d3c0-5558-4009-8be5-c727fe8e0780 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:10.766-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 049d7d49-41bf-4f26-9613-5bc6c85736af (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:10.949-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 2e62c02f-3fd3-4556-8917-d26ca1918c92 (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:39:10.973-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 867319f5-5437-4e11-9446-f7342b8a344d (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.977-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 075198a0-99aa-4cdf-b865-d611d48fa2db (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.978-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction d5d5bdbd-4a2c-4ca3-9282-2035bacb1c60 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.982-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 10111ba7-4dd0-431e-8f29-89f6568da8d4 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.985-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 6e85a613-5569-449f-ac14-4492a1c7c456 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.989-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction b880feb8-a30f-415d-9438-762995f1adc4 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.991-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction cc603f33-ba90-42b0-b9c4-cec17f6c40c8 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.994-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction b00b1123-eeb5-4742-a50f-ce7020605fba (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.996-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction fc3ad6b0-0262-4c98-a6e8-aa21eb411864 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:10.998-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ace227df-51da-49a8-bf31-986ed3e101de (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:39:11.010-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 807889b2-43a9-414a-a156-f49557ac61eb (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.012-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 4e6e3275-44f6-42b2-ab8e-ec6763eccca7 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.015-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction d0a61f85-4b41-4163-ab8f-78deabec7905 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.017-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction a105a3a7-0262-4850-8b08-d6fd4496e585 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.020-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 56db4bc8-8400-4f03-9d2e-b273e2e3e412 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.023-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction d49cbd03-a2c2-46d6-9e7c-03e471178d86 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.026-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction d6887230-e4f6-42f3-8e30-37bf32d6a699 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.029-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ecf69b80-d1e3-44fd-b2e0-3f495e1a7f36 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.032-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 9d813bdc-de0a-46ae-aeb5-2b67ece3fd59 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.035-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 6fdccbce-7ec6-408d-9b74-facc7a139898 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:39:11.469-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 05156f15-8e05-44ef-a80d-e405f08b9423 with status 400
2026-11-29T01:39:11.472-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 8a7c71a2-4ab6-4546-981a-6bbf8a370647 with status 400
2026-11-29T01:39:11.474-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction fe8bfe64-d632-4075-95c6-c5dc9ae2dec9 with status 400
2026-11-29T01:39:11.476-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 137bc0f5-c161-4920-92f8-380b88cc108f with status 400
2026-11-29T01:39:11.479-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction fe9883d5-fbde-45a0-99db-c188b738e54b with status 400
2026-11-29T01:39:11.482-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction e0a8836c-69b3-44bf-95a8-65bed3d416c8 with status 400
2026-11-29T01:39:11.485-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction dd0f9c53-9dea-4620-aba0-d58c5249ca0e with status 400
2026-11-29T01:39:11.488-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction a8a53baa-66fc-4520-b0e1-c34084300cf8 with status 400
2026-11-29T01:39:11.491-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 34e70cb8-b99c-457b-9dc0-7a2114230033 with status 400
2026-11-29T01:39:11.493-05:00 ERROR 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 7d27f7bc-f3ea-4245-bb63-d1d074ee6680 with status 400
2026-11-29T01:39:11.503-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 56dc762f-00a1-4adc-8afa-f208b266ee4c (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:39:11.672-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction a3e30856-0bb6-4a21-8da7-cffaae14a8e5 (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:39:11.690-05:00  WARN 2228 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8d56a378-2f6a-413d-bc93-048566e051df (ERROR): org.springframework.web.client.ResourceAccessException
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.065 s -- in com.monedasegura.decision.scoring.ScoringClientTests
[INFO] Running com.monedasegura.decision.scoring.ScoringModelClientTests
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.131 s -- in com.monedasegura.decision.scoring.ScoringModelClientTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-29T01:39:13.840-05:00  WARN 2228 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-29T01:39:13.845-05:00  WARN 2228 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:39:13.847-05:00  INFO 2228 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:39:13.870-05:00  INFO 2228 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:39:13.871-05:00  INFO 2228 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:39:13.877-05:00  INFO 2228 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.787 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:39:14.636-05:00  INFO 2228 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:39:14.643-05:00  INFO 2228 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:39:14.645-05:00  INFO 2228 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:39:14.652-05:00  INFO 2228 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.195 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 150, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\009-add-the-model-registry\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\009-add-the-model-registry\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\009-add-the-model-registry\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  02:09 min
[INFO] Finished at: 2026-11-29T01:39:21-05:00
[INFO] ------------------------------------------------------------------------
```
