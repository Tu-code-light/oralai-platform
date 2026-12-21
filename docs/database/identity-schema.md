# Identity Database Schema

Identity Service exclusively owns this schema and its Flyway history. All
timestamps use `TIMESTAMPTZ` (UTC instants). User emails are normalized to
lowercase by the application and protected by a case-insensitive unique index.
Refresh token values are never stored: only SHA-256 hex digests are persisted.

## Tables and constraints

| Table | Purpose and constraints |
| --- | --- |
| `users` | UUID primary key; full name, normalized unique email, password hash, active flag, failed-login count, optional lock expiry, creation/update timestamps. |
| `roles` | UUID primary key; unique role code and display name. |
| `permissions` | UUID primary key; unique permission code and description. |
| `user_roles` | Join table; composite primary key and local user/role foreign keys. User deletion cascades; assigned roles are restricted from deletion. |
| `role_permissions` | Join table; composite primary key and local role/permission foreign keys. |
| `refresh_tokens` | UUID primary key; user foreign key, family UUID, unique 64-character SHA-256 hex hash, expiry and revocation timestamps. Active-token and family lookup are indexed. |

`ON DELETE CASCADE` is used only for dependent association/token records.
Accounts reference roles with `ON DELETE RESTRICT`; role deletion cannot erase
an account's authorization assignment implicitly.

## Mermaid ERD

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : assigned
    ROLES ||--o{ USER_ROLES : contains
    ROLES ||--o{ ROLE_PERMISSIONS : grants
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : included
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS {
        uuid id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        boolean is_active
        integer failed_login_attempts
        timestamptz locked_until
        timestamptz created_at
        timestamptz updated_at
    }
    ROLES {
        uuid id PK
        varchar code UK
        varchar name
    }
    PERMISSIONS {
        uuid id PK
        varchar code UK
        varchar description
    }
    USER_ROLES {
        uuid user_id PK, FK
        uuid role_id PK, FK
    }
    ROLE_PERMISSIONS {
        uuid role_id PK, FK
        uuid permission_id PK, FK
    }
    REFRESH_TOKENS {
        uuid id PK
        uuid user_id FK
        uuid family_id
        varchar token_hash UK
        timestamptz expires_at
        timestamptz created_at
        timestamptz revoked_at
    }
```

## Version history

`V1__initial_schema.sql` creates the tables, indexes, constraints, initial role
and permission catalog, and default role-to-permission assignments.
`V2__auth_security_controls.sql` adds account-lockout state, refresh-token
families, and granular action permissions with idempotent role grants. Existing
refresh tokens are assigned a per-user family because their historical family
relationships cannot be reconstructed. Later migrations are forward-only
unless a specifically reviewed recovery migration is supplied; production
rollback means restoring a verified backup or applying a corrective forward
migration.
