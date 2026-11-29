VERDICT: PASS

## Summary
- Adds a stateless HS256 JWT resource server, `POST /auth/login`, `GET /me`, problem+json 401/403 handlers, and the shared `web` error and paging types.
- Login treats an unknown email, an inactive user and a wrong password the same way, and runs a dummy BCrypt check for unknown emails.
- The JWT secret is validated at startup (32-byte minimum, message names `JWT_SECRET`). No secret is committed under `src/main`.
- `DemoUserSeeder` is idempotent and stays off when the password is blank.
- Tests cover every acceptance criterion, and docs are updated. Checks passed (BUILD SUCCESS).

## Findings
None.

## Notes
- `PageParams` is a record with `@Min`/`@Max` and is meant to be bound as `@Valid`. That works for the test controller, and later tasks need to follow the same pattern.
- The bean validation `@Valid` binding for `PageParams` depends on the handler mapping in `ApiExceptionHandler`. The tests exercise it, so this is fine.
