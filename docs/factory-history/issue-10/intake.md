DECISION: ACCEPT
RISK: high
SURFACES: security
RESCOPED: no

## Summary
- Accepted: the four user-admin operations (`GET/POST /users`, `PATCH /users/{userId}`, `GET /roles`) are already defined in `decision-api.yaml`, so the contract doesn't need to change.
- The auth code from #8 (`rbac` package, `UserDirectory`, `UserResponse`, login lowercasing emails) is merged and gives this task what it needs to build on.
- The follow-ups from the #7 security review (lowercase emails, never return the entity) are part of the scope.
- Rated high risk because it changes credentials, role assignment and account deactivation.

## Scope
Build the `users` tag of `decision-api.yaml` in the `rbac` package. All four operations require `hasAuthority('USER_ADMIN')`. Callers without it get 403 and unauthenticated callers get 401, both as problem+json.

- **`GET /users`**: returns a plain JSON array of `User`, not a page, because the contract defines an array. It lists every user except the two inactive seed system users (`*@monedasegura.local`) and orders them by full name. Each `User` carries the roles sorted by code and the de-duplicated permissions of those roles, built the same way login and `/me` build them today.
- **`POST /users`** takes `{fullName ≤120, email (valid format), password ≥10, roles ≥1 of RoleCode}`.
  - The email is trimmed and lowercased before the uniqueness check and before storing.
  - The password is stored as a BCrypt hash, the user is saved with `active = true`, and one `user_role` row with `assigned_at` is written per role.
  - Returns 201 with `User`.
  - Returns 409 when the email already exists, compared case-insensitively.
  - Returns 400 problem+json with field-level `errors` for invalid input, including an unknown role code.
- **`PATCH /users/{userId}`** takes `{roles?, active?}` with at least one of them.
  - `roles` (≥1) replaces the user's whole role set. `active` sets the flag. Users are never deleted.
  - Returns 200 with `User`.
  - Returns 400 for an empty body or an empty role list, and 404 for an unknown id.
  - An admin who tries to deactivate themself, or to remove ADMIN from their own roles, gets 403 problem+json. The caller is identified with `CurrentUser.id()`.
  - After the change, logins of a deactivated user return 401, and a role change shows in `/me` on the user's next login.
- **`GET /roles`**: the 5 roles from the migration-seeded catalog, each with `code`, `name` and its permission codes.
- Responses are always DTOs and never the `AppUser` entity, so the password hash is never serialized.
- Tests cover acceptance criteria 1 to 5 of the issue, using `TestAuth` for users and tokens. There is a 403 test with an ANALYST on each of the four endpoints.

Left out, as the issue states: password reset, email invitations, editing role permissions, and an audit log. No new migration is expected. The schema in `V1` already has every column needed.

## Why
`decision-api.yaml` (lines 652-740 and the `User`/`Role` schemas) fully specifies these operations. The `rbac` package already has the entities, repositories and `UserDirectory.describe`, which produces the contract's `User` shape, so this is one contained PR. The issue mentions reusing `PageResponse`, but the contract returns a plain array for `GET /users`, and the docs win.

Two points need care, which is why the risk is high. `app_user.email` in `V1__schema.sql` is unique only with exact case, so the code has to lowercase emails before checking and storing them; `AuthService` already lowercases emails at login. The self-lockout guard also has to hold for both deactivation and removing one's own ADMIN role.

## Questions
