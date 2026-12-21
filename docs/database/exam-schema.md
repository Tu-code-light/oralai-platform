# Exam Service Database Schema

Exam Service exclusively owns `exam_sessions` and local actor assignments in
its PostgreSQL database. Flyway applies `V1__initial_schema.sql` and
`V2__exam_session_ownership.sql`; Hibernate uses
`ddl-auto=validate`. Subject IDs are external UUID references checked by an
authenticated Academic Service API call; there is no cross-service database
foreign key. Use a reviewed forward migration or planned restore rather than
assuming an automatic production rollback is safe.

## `exam_sessions`

| Column | Type | Constraints |
| --- | --- | --- |
| `id` | UUID | Primary key |
| `subject_id` | UUID | Required external reference to Academic Service |
| `title` | VARCHAR(200) | Required; nonblank |
| `start_time`, `end_time` | TIMESTAMPTZ | Required; end must be after start |
| `duration_minutes` | INTEGER | Required; positive |
| `status` | VARCHAR(16) | `DRAFT`, `SCHEDULED`, `IN_PROGRESS`, `COMPLETED`, or `CANCELLED` |
| `created_at`, `updated_at` | TIMESTAMPTZ | Required |
| `created_by` | UUID | Nullable for legacy rows; verified creator Identity UUID |
| `version` | BIGINT | Required optimistic-lock version |

Indexes cover `subject_id`, `status`, and `start_time`.

`exam_session_officers` and `exam_session_candidates` assign verified Identity
UUIDs to sessions. Both tables reference the local exam session with
`ON DELETE CASCADE`, store `assigned_by` and `assigned_at`, and deliberately
omit cross-service Identity foreign keys. New exam officers are assigned to
sessions they create. Existing sessions are not automatically assigned and
must be assigned by administrators.

```mermaid
erDiagram
    EXAM_SESSIONS {
        UUID id PK
        UUID subject_id "external reference; no FK"
        VARCHAR title
        TIMESTAMPTZ start_time
        TIMESTAMPTZ end_time
        INTEGER duration_minutes
        VARCHAR status
        UUID created_by
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        BIGINT version
    }
    EXAM_SESSION_OFFICERS {
        UUID exam_session_id PK, FK
        UUID officer_id PK "external Identity UUID"
        UUID assigned_by
        TIMESTAMPTZ assigned_at
    }
    EXAM_SESSION_CANDIDATES {
        UUID exam_session_id PK, FK
        UUID candidate_id PK "external Identity UUID"
        UUID assigned_by
        TIMESTAMPTZ assigned_at
    }
```

## Lifecycle policy

Allowed transitions are `DRAFT -> SCHEDULED | CANCELLED`,
`SCHEDULED -> IN_PROGRESS | CANCELLED`, and
`IN_PROGRESS -> COMPLETED | CANCELLED`. `COMPLETED` and `CANCELLED` are
terminal. Only `DRAFT` sessions can currently be deleted. No Submission
Service dependency API exists yet, so cross-service submission counts cannot
be queried; restricting deletion to drafts prevents deleting sessions after
they become available for examination.
