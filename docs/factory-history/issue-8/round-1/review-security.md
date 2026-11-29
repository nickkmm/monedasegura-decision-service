VERDICT: PASS

## Summary
- Adds a stateless HS256 JWT resource server, `POST /auth/login`, `GET /me`, RFC 9457 error handling and an opt-in demo user seeder.
- The secret comes only from `JWT_SECRET`. It must be at least 32 bytes, checked at startup. The decoder accepts HS256 only and keeps the default `exp` validation.
- Authorities are the `permissions` claim with no prefix, and no `ROLE_` authorities are derived. Only login and health are public.
- Login does not reveal which accounts exist: unknown, inactive and wrong-password attempts get the same 401 and each runs one BCrypt check. Responses are DTOs with no hash.
- No secrets are committed. The only literal secret is the labelled test value under `src/test/resources`.

## Findings
None.

## Notes
- `rbac/AuthService.java:126,130` and `rbac/DemoUserSeeder.java:235`: BCrypt only uses the first 72 bytes of a password. Depending on the Spring Security version, a longer password is either truncated or throws `IllegalArgumentException`. If it throws, a long password on login ends in the catch-all 500 (generic detail, no leak) instead of 401. A later task could add `@Size(max = 72)` to `LoginRequest.password`, or handle that case as a bad credential.
- `/auth/login` has no rate limit or account lockout, so credential brute force is not throttled. The spec puts this out of scope. Track it before any public deployment.
- `DemoUserSeeder` gives all six demo users, ADMIN included, the same password and does not check its strength. Make sure `DEMO_USERS_PASSWORD` stays empty in any non-demo environment. A minimum-length check or a log warning when it is set would help.
- This is stateless by design (model.md §4), and the code comments say so. A deactivated user, or one whose roles were removed, keeps their old permissions until `exp`, up to 8 h. `/me` still returns 200 for an inactive user who holds a valid token.
- `ApiExceptionHandler.handleAuthentication` puts `ex.getMessage()` into `detail`. That is safe today because only this code throws inside controllers, but future code must not throw `AuthenticationException`s whose messages carry internal detail.
- There is no issuer or audience claim. That is acceptable while this service is the only one that issues and accepts these tokens (out of scope per the spec).
