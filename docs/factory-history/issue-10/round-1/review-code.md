VERDICT: PASS

## Summary
- Adds `UserAdminController` and `UserAdminService` with `GET /users`, `POST /users`, `PATCH /users/{userId}` and `GET /roles`. Each handler is guarded by `hasAuthority('USER_ADMIN')`.
- Create trims and lowercases the email, rejects the reserved domain, checks uniqueness case-insensitively and maps `DataIntegrityViolationException` to 409. It also caps the password at 72 bytes through a small `MaxUtf8Bytes` validator.
- Update implements the self-lockout guard, replaces roles by deleting, flushing, then inserting so kept roles keep their `assigned_at`, and rejects an empty body through `@AssertTrue`.
- Responses are DTOs only. There is no migration, and the existing `UserDirectory` and `web` exceptions are reused.
- `UserAdminControllerTests` is in place and `checks.md` reports it green.

## Findings
None.

## Notes
- `roles()` runs one permission query per role (5 roles), which is fine at this size.
- The `@Pattern` on `email` is a slightly indirect way to express the reserved-domain rule, but it gives the required `email` error field.
