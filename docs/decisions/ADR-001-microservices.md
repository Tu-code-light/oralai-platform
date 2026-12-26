# ADR-001: Adopt Microservices

- **Status:** Accepted
- **Decision:** Organize ORALAI as independently deployable services around
  business capabilities, with an API Gateway and a separate Python AI Core.
- **Context:** Identity, academic content, exams, submissions, and scoring have
  separate ownership and persistence lifecycles.
- **Consequences:** Each service owns its data, migrations, APIs, tests, and
  deployment artifact. Services communicate through documented APIs and UUIDs;
  cross-service database access, foreign keys, and shared persistence models
  are prohibited. The initial monorepo contains skeletons only.
