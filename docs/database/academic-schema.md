# Academic Service Database Schema

Academic Service exclusively owns its `subjects`, `questions`,
`learning_outcomes`, and `question_learning_outcomes` tables in its PostgreSQL
database. Flyway applies additive versioned migrations; Hibernate uses
`ddl-auto=validate`. Lecturer assignments are stored locally and do not have a
cross-service foreign key to Identity. Do not roll back this migration automatically in
production—use a reviewed forward migration or a planned restore.

## Tables and constraints

### `subject_lecturers`

| Column | Type | Constraints |
| --- | --- | --- |
| `subject_id` | UUID | Part of primary key; local FK to `subjects.id`, cascades on subject deletion |
| `lecturer_id` | UUID | Part of primary key; external Identity UUID, no cross-service FK |
| `assigned_by` | UUID | Required actor UUID from verified Identity token |
| `assigned_at` | TIMESTAMPTZ | Required; defaults to current time |

### `subjects`

| Column | Type | Constraints |
| --- | --- | --- |
| `id` | UUID | Primary key |
| `code` | VARCHAR(50) | Required; case-insensitive unique index; nonblank |
| `name` | VARCHAR(150) | Required; nonblank |
| `description` | VARCHAR(1000) | Nullable |
| `is_active` | BOOLEAN | Required; defaults to `true` |
| `created_at`, `updated_at` | TIMESTAMPTZ | Required |
| `version` | BIGINT | Required optimistic-lock version |

### `questions`

| Column | Type | Constraints |
| --- | --- | --- |
| `id` | UUID | Primary key |
| `subject_id` | UUID | Required local FK to `subjects.id`, delete restricted |
| `content` | VARCHAR(10000) | Required; nonblank |
| `question_type` | VARCHAR(32) | `OPEN_ENDED`, `SHORT_ANSWER`, or `ESSAY` |
| `difficulty` | VARCHAR(16) | `EASY`, `MEDIUM`, or `HARD` |
| `points` | NUMERIC(10,2) | Required; greater than zero |
| `status` | VARCHAR(16) | `ACTIVE` or `INACTIVE`; existing rows migrate to `ACTIVE` |
| `created_at`, `updated_at` | TIMESTAMPTZ | Required |
| `version` | BIGINT | Required optimistic-lock version |

Indexes cover question subject, difficulty, type, and creation time. Subject
codes are normalized to uppercase by the application and protected by a
case-insensitive unique database index. A subject cannot be deleted while a
question or learning outcome references it.

### `learning_outcomes`

| Column | Type | Constraints |
| --- | --- | --- |
| `id` | UUID | Primary key |
| `subject_id` | UUID | Required local FK to `subjects.id`, delete restricted |
| `code` | VARCHAR(50) | Required; case-insensitive unique within a subject |
| `title` | VARCHAR(200) | Required |
| `description` | VARCHAR(2000) | Nullable |
| `level` | VARCHAR(64) | Required opaque taxonomy value; taxonomy not yet standardized |
| `is_active` | BOOLEAN | Required; defaults to `true` |
| `created_at`, `updated_at` | TIMESTAMPTZ | Required |
| `version` | BIGINT | Required optimistic-lock version |

### `question_learning_outcomes`

| Column | Type | Constraints |
| --- | --- | --- |
| `question_id` | UUID | Part of primary key; local FK to `questions.id`, cascades on question deletion |
| `learning_outcome_id` | UUID | Part of primary key; local FK to `learning_outcomes.id`, deletion restricted |

Each question may be linked to zero or more outcomes. The application rejects
links across different subjects. Outcome deletion is blocked while referenced.

## Entity relationship

```mermaid
erDiagram
    SUBJECTS ||--o{ QUESTIONS : contains
    SUBJECTS ||--o{ LEARNING_OUTCOMES : defines
    QUESTIONS }o--o{ LEARNING_OUTCOMES : maps
    SUBJECTS ||--o{ SUBJECT_LECTURERS : assigned
    SUBJECTS {
        UUID id PK
        VARCHAR code UK
        VARCHAR name
        VARCHAR description
        BOOLEAN is_active
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        BIGINT version
    }
    QUESTIONS {
        UUID id PK
        UUID subject_id FK
        VARCHAR content
        VARCHAR question_type
        VARCHAR difficulty
        DECIMAL points
        VARCHAR status
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        BIGINT version
    }
    LEARNING_OUTCOMES {
        UUID id PK
        UUID subject_id FK
        VARCHAR code
        VARCHAR title
        VARCHAR description
        VARCHAR level "opaque until taxonomy is approved"
        BOOLEAN is_active
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        BIGINT version
    }
    SUBJECT_LECTURERS {
        UUID subject_id PK, FK
        UUID lecturer_id PK "external Identity UUID"
        UUID assigned_by
        TIMESTAMPTZ assigned_at
    }
```

`V2__subject_lecturer_assignments.sql` creates the assignment table and index.
`V3__learning_outcomes_and_question_status.sql` adds the LO tables and
question status without rewriting existing question data; the new status
column's `ACTIVE` default preserves the established visibility behavior.
Lecturer-created subjects are assigned to their creator; administrators may
manage assignments through the subject API.
