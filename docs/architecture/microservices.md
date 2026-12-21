# Microservices

## Services

- `api-gateway` routes external traffic and must not own business rules.
- `identity-service` owns identities, roles, permissions, and refresh tokens.
- `academic-service` owns subjects, learning outcomes, questions, and their
  local question-to-outcome links.
- `exam-service` owns exam sessions.
- `submission-service` owns submissions and submission answers.
- `scoring-service` owns scores and grading records.
- `ai-core` is an independently deployable Python API and does not access Java
  service databases.

Each service owns its code, API contract, configuration, migrations, tests, and
deployment artifact. Initial synchronous service communication uses documented
REST APIs and UUID identifiers.

## Boundaries

Do not access another service's tables, import its repositories or JPA entities,
create cross-service foreign keys, or introduce circular service dependencies.
Keep database and migration ownership local to each service. The current
initialization creates no databases or inter-service integrations.
