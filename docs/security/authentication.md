# Authentication

Identity Service owns credentials, account state, role assignments, refresh
tokens, and access-token issuance. All public API routes use `/api/v1`.

## Endpoints

| Method and path | Authentication | Result |
| --- | --- | --- |
| `POST /api/v1/auth/login` | Public | Verifies email/password and returns a short-lived access token and opaque refresh token. |
| `POST /api/v1/auth/refresh` | Refresh token in request body | Rotates the refresh token and issues a new access token. |
| `POST /api/v1/auth/logout` | Refresh token in request body | Revokes that refresh token; returns `204`. |
| `GET /api/v1/auth/me` | Bearer access token | Returns safe current-user fields only. |
| `POST /api/v1/auth/service-token` | HTTP Basic client credentials | Issues a short-lived, audience-restricted service token from configured grants. |
| `GET /.well-known/jwks.json` | Public | Publishes public signing keys only. |

User management:

| Method and path | Required authority |
| --- | --- |
| `POST /api/v1/users` | `ROLE_ADMIN`, `USER_CREATE`, or legacy `USER_MANAGE`; non-administrators may create candidates only |
| `GET /api/v1/users`, `GET /api/v1/users/{id}` | `USER_READ` |
| `PATCH /api/v1/users/{id}` | `USER_UPDATE` or legacy `USER_MANAGE` |
| `PATCH /api/v1/users/{id}/status` | `USER_DISABLE` or legacy `USER_MANAGE` |
| `PUT /api/v1/users/{id}/roles`, role/permission management | `ROLE_MANAGE`; non-administrators cannot assign non-candidate roles. |

There is no public registration endpoint. New users default to `CANDIDATE`;
only an administrator can supply another role or assign a non-candidate role
later. Password hashes and key material are never returned.

## Token lifecycle

- Passwords are hashed with BCrypt (work factor 12), with a 72-byte UTF-8
  input limit; login errors do not reveal whether an account exists, and
  missing accounts receive a dummy hash check.
- Refresh tokens contain 256 bits of cryptographically secure randomness. Only
  SHA-256 hashes are persisted.
- A successful refresh revokes the presented token and issues a replacement in
  one database transaction. A replay revokes every active token in the
  affected token family and returns `401`; unrelated sessions remain active.
- Logout revokes the submitted refresh token. Disabling an account or changing
  its roles revokes its active refresh tokens.
- Five consecutive invalid password attempts lock the account for 15 minutes
  by default. Configure `AUTH_MAX_FAILED_ATTEMPTS` and `AUTH_LOCK_DURATION`;
  successful login clears the failed-attempt counter. Generic login failures
  avoid disclosing whether an account exists.
- Security audit events record login, refresh/reuse, logout, role changes, and
  account status changes using user IDs and outcomes only; credentials and
  token values are not audit fields.
- Access tokens are short-lived (10 minutes by default). Revoking a refresh
  token does not revoke an already-issued access token; access remains valid
  until its `exp` time.

Desktop and other clients must use TLS, keep refresh tokens in platform-secure
storage, and avoid logging credentials or token values. The API currently
returns the refresh token in JSON rather than setting a browser cookie.
The API Gateway also applies a process-local authentication rate limit. It is
not shared across gateway replicas, so production deployments should add a
distributed edge/API-management limit. Account lockout is database-backed and
applies across Identity Service replicas.

## Errors

Invalid credentials or bearer tokens return `401`; missing permissions return
`403`; malformed requests return `400`; duplicate emails and data conflicts
return `409`. Authentication responses use a generic message to reduce account
enumeration.
