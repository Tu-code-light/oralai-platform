# Database Ownership

Each business service owns an independent PostgreSQL database and Flyway
history. Shared IDs are external UUID references, never cross-service
foreign keys or shared JPA entities.

```mermaid
flowchart LR
    ID[Identity Service] --> IDDB[(Identity DB<br/>users, roles, permissions,<br/>user_roles, role_permissions,<br/>refresh_tokens)]
    AC[Academic Service] --> ACDB[(Academic DB<br/>subjects, questions)]
    EX[Exam Service] --> EXDB[(Exam DB<br/>exam_sessions)]
    SU[Submission Service] --> SUDB[(Submission DB<br/>submissions, submission_answers)]
    SC[Scoring Service] --> SCDB[(Scoring DB<br/>scores, grading_records)]
    EX -. "subject UUID validated over HTTP" .-> AC
```

Exam Service calls the Academic Service API for subject validation using a
short-lived service token with the `academic-service` audience and
`SUBJECT_READ` permission. It does not read Academic Service's database.
