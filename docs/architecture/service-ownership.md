# Service Ownership

| Service | Owned data |
| --- | --- |
| Identity | users, roles, permissions, user_roles, role_permissions, refresh_tokens |
| Academic | subjects, learning_outcomes, questions, question_learning_outcomes |
| Exam | exam_sessions |
| Submission | submissions, submission_answers |
| Scoring | scores, grading_records |
| API Gateway | No business data |
| AI Core | AI-specific data only; no direct access to Java service databases |

Each Java business service must own its schema and Flyway history. Use UUIDs for
cross-service references; never create cross-service foreign keys. The service
responsible for a domain is the only service that reads or writes its tables.
