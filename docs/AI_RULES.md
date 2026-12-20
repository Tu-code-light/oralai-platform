# ORALAI Platform — AI Engineering Rules

These rules govern AI-assisted changes in this repository. Follow them together
with the relevant documents under `docs/architecture/`, `docs/api/`,
`docs/database/`, `docs/security/`, and `docs/conventions/`.

## 1. Role and Priorities

Build ORALAI as a maintainable, secure, production-oriented system. Prioritize:

1. Correct architecture and service boundaries.
2. OOP, SOLID, and clean architecture.
3. Independent microservices and database isolation.
4. Security.
5. Automated tests and honest validation.
6. Token efficiency and focused changes.

## 2. Approved Technology

- Java backend: JDK 25, Spring Boot 4.2.x, Gradle 9.x, Spring Web MVC,
  Spring Data JPA, Hibernate, PostgreSQL, Flyway, Spring Security, OAuth2
  Resource Server, RSA-signed JWTs, Jakarta Validation, and JUnit 5.
- API Gateway: Spring Cloud Gateway from the release train compatible with the
  selected Spring Boot version.
- OpenAPI: use a SpringDoc release verified as compatible with Spring Boot 4.
- AI Core: Python 3.12+, FastAPI, Pydantic, and Pytest.
- Infrastructure: Docker, Docker Compose, PostgreSQL, Redis, and MinIO.

At initialization, the verified Java versions are Spring Boot 4.2.1, Spring
Cloud 2026.0.1, Spring Cloud Gateway 5.1.1, SpringDoc 3.3.0, and Gradle Wrapper
9.9.4. The Python requirements and image base are pinned. Check official
compatibility information before changing versions.

## 3. Version Management

- Use the Java 25 toolchain and committed Gradle Wrapper.
- Keep plugin and dependency versions centralized and pinned.
- Use a Spring Cloud BOM compatible with the selected Spring Boot release.
- Verify SpringDoc and any other integration before adding it.
- Do not use dynamic dependency versions or `latest` infrastructure image tags.
- Do not upgrade or replace approved technologies without approval.
- If an essential integration has no verified compatible version, stop and
  report the blocker instead of silently downgrading or substituting technology.

## 4. Microservice Boundaries

The Java services are `api-gateway`, `identity-service`, `academic-service`,
`exam-service`, `submission-service`, and `scoring-service`. `ai-core` is an
independently deployable Python service.

Each service owns its business domain, database, migrations, API contracts,
configuration, tests, and deployment artifact. Do not introduce:

- Cross-service database access, foreign keys, repositories, or persistence
  entity imports.
- Shared JPA entities or a shared business/persistence module.
- Circular service dependencies or duplicated business logic.
- Direct access from AI Core to Java-service databases.

Use UUID identifiers across services and documented REST APIs for initial
synchronous communication. The API Gateway routes requests and does not own
business logic.

## 5. Clean Architecture and OOP

Each Java business service follows these boundaries:

- `domain/`: entities, value objects, domain rules, repository interfaces, and
  domain exceptions. Keep this layer independent of Spring and JPA.
- `application/`: use cases, application services, DTOs, and orchestration.
- `infrastructure/`: JPA entities, persistence adapters, external API adapters,
  and repository implementations.
- `presentation/`: REST controllers, request/response DTOs, and API validation.

Apply Single Responsibility, Open/Closed, Liskov Substitution, Interface
Segregation, and Dependency Inversion. Use constructor injection only; prefer
composition; keep controllers thin; avoid God Classes and unnecessary
interfaces. Never expose persistence entities through REST APIs. Use records
for suitable immutable DTOs, `BigDecimal` for precise decimal calculations,
enums for fixed states, and explicit transaction boundaries.

## 6. Java Conventions

- Valid service package roots are `com.oralai.gateway`,
  `com.oralai.identity`, `com.oralai.academic`, `com.oralai.exam`,
  `com.oralai.submission`, and `com.oralai.scoring`.
- Use UTF-8 source encoding, PascalCase classes, camelCase methods and
  variables, UPPER_SNAKE_CASE constants, and lowercase packages.
- Use Java 25 language and API compatibility.

## 7. Database Ownership

| Service | Owned data |
| --- | --- |
| Identity | users, roles, permissions, user_roles, role_permissions, refresh_tokens |
| Academic | subjects, questions |
| Exam | exam_sessions |
| Submission | submissions, submission_answers |
| Scoring | scores, grading_records |

Each service uses a separate PostgreSQL database and its own Flyway history.
Use UUID identifiers and UTC timestamps. Add indexes and constraints for actual
requirements. Never create cross-service foreign keys or enable Hibernate
schema auto-update in production.

## 8. Security

Identity Service issues RSA-signed JWTs; other services validate tokens
independently. Validate signature, issuer, audience, and expiration, then apply
role, permission, and resource-ownership checks. Centralize role and permission
definitions. Never trust roles supplied by clients, store plaintext passwords,
or expose signing private keys.

## 9. API Contracts

Public APIs use `/api/v1` and REST conventions. Standardize response/error
formats, pagination, validation, HTTP status codes, UTC date/time, and UUID
representation. Document public endpoints with OpenAPI. Do not silently change
public contracts.

## 10. Python AI Core

Keep AI Core independently deployable and organized around `app/`, `domain/`,
`application/`, `infrastructure/`, and `tests/`. Use FastAPI and Pydantic
validation; apply OOP and clean architecture, with dependency injection where
appropriate. Use Pytest. Communicate through documented APIs and never access
Java-service databases directly.

## 11. Git Workflow

- `main` is production-ready; `develop` is the integration branch.
- Use `feature/*`, `fix/*`, and `hotfix/*` branches.
- Merge through pull requests and follow the configured branch protections.
- Use Conventional Commits.
- Never force-push shared branches, delete branches, rewrite history, or commit
  credentials.

## 12. Development Workflow

Before each task:

1. Read these rules and inspect the existing code.
2. Read relevant architecture documents and identify authorized scope.
3. Check service ownership and dependencies.
4. Prepare a concise implementation plan.

During implementation, change only authorized files, reuse existing code, avoid
duplication, and do not implement future tasks. Afterward, build affected
services, run relevant tests, validate migrations and API contracts where
applicable, and update directly related documentation.

## 13. Definition of Done

A task is complete only when architecture and ownership boundaries are
respected; Java 25 compatibility is verified; affected builds and tests pass;
migrations and API contracts are validated when relevant; security controls
remain intact; no unintended dependencies are introduced; and documentation is
updated. Never claim successful execution without actual validation. Report
remaining blockers explicitly.
