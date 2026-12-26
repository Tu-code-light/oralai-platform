# Infrastructure Architecture

This document describes the shared local development infrastructure for the ORALAI Platform and defines the database, Redis, MinIO, network, and Flyway configuration contract for every service.

For operational commands, backup steps, and troubleshooting, see [infrastructure/docker/README.md](../../infrastructure/docker/README.md).

## 1. Topology Overview

```mermaid
flowchart LR
    subgraph Host["Local Host Processes (Optional Dev Mode)"]
        JavaHost["Java Services / AI Core on Host (127.0.0.1)"]
    end

    subgraph Network["Docker Network: oralai-network"]
        GW["api-gateway"]
        ID["identity-service"]
        AC["academic-service"]
        EX["exam-service"]
        SU["submission-service"]
        SC["scoring-service"]
        AI["ai-core (Python)"]

        PG[("postgres:5432\n(5 isolated DBs)")]
        RD[("redis:6379\n(cache only)")]
        MO[("minio:9000 / :9001\n(S3 object store)")]
    end

    GW --> RD
    ID -->|"oralai_identity"| PG
    ID --> RD
    AC -->|"oralai_academic"| PG
    AC --> MO
    EX -->|"oralai_exam"| PG
    EX --> RD
    SU -->|"oralai_submission"| PG
    SU --> MO
    SC -->|"oralai_scoring"| PG
    SC --> MO
    AI --> MO
    AI --> RD
    JavaHost -.->|"127.0.0.1:5432 / 6379 / 9000"| PG
```

## 2. Infrastructure Components & Pinned Versions

All containers defined in [`docker-compose.yml`](../../docker-compose.yml) use pinned, stable image versions. `:latest` tags are prohibited by [docs/AI_RULES.md](../AI_RULES.md).

| Component | Image | Role | Volumes | Ports (Loopback-Bound) |
| --- | --- | --- | --- | --- |
| **PostgreSQL** | `postgres:17.12-alpine` | Relational persistence for the five business services (one cluster, five isolated databases) | `oralai_postgres_data` -> `/var/lib/postgresql/data` | `127.0.0.1:${POSTGRES_PORT:-5432}:5432` |
| **Redis** | `redis:7.4.12-alpine` | Distributed cache, rate-limiting, and ephemeral coordination state (not a system of record) | `oralai_redis_data` -> `/data` | `127.0.0.1:${REDIS_PORT:-6379}:6379` |
| **MinIO** | `pgsty/minio:RELEASE.2026-08-04T00-00-00Z` | S3-compatible object storage for audio recordings, submissions, and media assets | `oralai_minio_data` -> `/data` | `127.0.0.1:${MINIO_API_PORT:-9000}:9000`, `127.0.0.1:${MINIO_CONSOLE_PORT:-9001}:9001` |

> [!NOTE]
> **MinIO Image Selection:** Upstream `minio/minio` on Docker Hub and `quay.io/minio/minio` stopped anonymous community image distribution in September 2026, while `quay.io/minio/aistor/minio` requires a license token file to process S3 operations. `pgsty/minio:RELEASE.2026-08-04T00-00-00Z` is a pinned, open-source MinIO build compatible with standard `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD`, S3 API (`:9000`), and Web Console (`:9001`).

## 3. Networking & DNS Rules

- All infrastructure containers attach to a shared user-defined bridge network named `oralai-network`.
- **Container-to-container communication** must always use Compose service DNS names:
  - PostgreSQL: `postgres:5432`
  - Redis: `redis:6379`
  - MinIO S3 API: `minio:9000`
  - MinIO Console: `minio:9001`
- **Never use `localhost` or `127.0.0.1` for inter-container connections.** Inside a container, `localhost` refers to that container's own loopback interface, not the host or sibling containers.
- Host port bindings are restricted to `127.0.0.1` so workstation-run processes can connect via `localhost:<port>` without exposing services to external network interfaces.

## 4. PostgreSQL Multi-Database Isolation

Consistent with [ADR-001](../decisions/ADR-001-microservices.md), [Service Ownership](./service-ownership.md), and [Database Architecture](../database/README.md), ORALAI enforces strict database-per-service isolation inside the shared local PostgreSQL instance:

- **Initialization Administrator (`POSTGRES_ADMIN_USER`)**: Used strictly for cluster bootstrap, schema-level DBA tasks, and health checks. **Services must never use this superuser at runtime.**
- **Encoding & Time**: Initialized with `UTF8` encoding, PostgreSQL 17 `builtin` `C.UTF-8` locale provider, and `UTC` timezone (`TZ=UTC`, `PGTZ=UTC`).
- **Role Isolation**: [`01-init-databases.sh`](../../infrastructure/docker/postgres/init/01-init-databases.sh) creates each service user with `LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE INHERIT NOREPLICATION NOBYPASSRLS`.
- **Privilege Boundaries**:
  - `PUBLIC` privileges are revoked from every database (`oralai_identity`, `oralai_academic`, `oralai_exam`, `oralai_submission`, `oralai_scoring`, `postgres`, `template1`, and `${POSTGRES_ADMIN_DB}`).
  - `PUBLIC` privileges are revoked from schema `public` inside each service database.
  - Each service user owns only its corresponding database and `public` schema, giving it full DDL/DML capabilities for its own Flyway migrations and tables while denying connection to every other database.

> [!IMPORTANT]
> PostgreSQL runs `/docker-entrypoint-initdb.d/` scripts **only when `oralai_postgres_data` is freshly initialized**. To reset the database cleanly without losing MinIO or Redis volumes, back up any needed schemas first and recreate only `oralai_postgres_data` as documented in [infrastructure/docker/README.md](../../infrastructure/docker/README.md#safely-recreate-a-fresh-postgresql-environment).

## 5. Redis & MinIO Design Notes

### Redis

- **Role:** Cache, short-lived session/token state, and rate limiting. Redis is **not** a system of record; authoritative business state belongs in each service's PostgreSQL database.
- **Security & Persistence:** Requires `REDIS_PASSWORD` from `.env` (injected via a `0600` runtime config file rather than process CLI arguments). Persistence uses AOF (`appendonly yes`, `appendfsync everysec`) and RDB snapshots (`save 60 1`) on `oralai_redis_data`.

### MinIO

- **Role:** S3-compatible object storage for exam prompts, oral audio submissions, and scoring artifacts.
- **Credentials & Endpoints:** Configured via `MINIO_ROOT_USER` and `MINIO_ROOT_PASSWORD` in `.env`. API listens on port `9000` (`http://minio:9000` in Docker, `http://localhost:9000` on host); Console listens on port `9001` (`http://localhost:9001`).
- **Least Privilege Note:** In higher environments (and when application S3 adapters are implemented), provision dedicated bucket-scoped IAM access keys per service instead of using `MINIO_ROOT_USER` in application configs.

## 6. Service Configuration Reference

The repository currently contains service skeletons without runtime persistence dependencies (added in subsequent tasks). When adding `spring-boot-starter-data-jpa`, PostgreSQL JDBC driver, `spring-boot-starter-flyway`, and `org.flywaydb:flyway-database-postgresql` (required in Spring Boot 4.2), each service must use its own isolated configuration below.

### 6.1 Summary Matrix

| Service | Package Root | Database | Username Env Var / Value | Password Env Var | Host JDBC URL | Container JDBC URL | Flyway History Table |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `identity-service` | `com.oralai.identity` | `oralai_identity` | `IDENTITY_DB_USER` (`oralai_identity_user`) | `IDENTITY_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/oralai_identity` | `jdbc:postgresql://postgres:5432/oralai_identity` | `flyway_schema_history` (in `oralai_identity`) |
| `academic-service` | `com.oralai.academic` | `oralai_academic` | `ACADEMIC_DB_USER` (`oralai_academic_user`) | `ACADEMIC_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/oralai_academic` | `jdbc:postgresql://postgres:5432/oralai_academic` | `flyway_schema_history` (in `oralai_academic`) |
| `exam-service` | `com.oralai.exam` | `oralai_exam` | `EXAM_DB_USER` (`oralai_exam_user`) | `EXAM_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/oralai_exam` | `jdbc:postgresql://postgres:5432/oralai_exam` | `flyway_schema_history` (in `oralai_exam`) |
| `submission-service` | `com.oralai.submission` | `oralai_submission` | `SUBMISSION_DB_USER` (`oralai_submission_user`) | `SUBMISSION_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/oralai_submission` | `jdbc:postgresql://postgres:5432/oralai_submission` | `flyway_schema_history` (in `oralai_submission`) |
| `scoring-service` | `com.oralai.scoring` | `oralai_scoring` | `SCORING_DB_USER` (`oralai_scoring_user`) | `SCORING_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/oralai_scoring` | `jdbc:postgresql://postgres:5432/oralai_scoring` | `flyway_schema_history` (in `oralai_scoring`) |
| `api-gateway` | `com.oralai.gateway` | *None* | *N/A* | *N/A* | *N/A* | *N/A* | *N/A* |
| `ai-core` | Python (`app/`) | *None (no direct DB access)* | *N/A* | *N/A* | *N/A* | *N/A* | *N/A* |

> [!WARNING]
> Never commit passwords or embed production credentials in `application.yml`. Always inject credentials via environment variables (or secrets management in production) and keep `spring.jpa.hibernate.ddl-auto: validate` so Flyway remains the sole schema authority.

### 6.2 `identity-service`

- **Database Name:** `oralai_identity`
- **Username:** `oralai_identity_user` (`${IDENTITY_DB_USER:oralai_identity_user}`)
- **Password:** `${IDENTITY_DB_PASSWORD}`
- **JDBC URL (Host):** `jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${IDENTITY_DB_NAME:oralai_identity}`
- **JDBC URL (Container):** `jdbc:postgresql://postgres:5432/oralai_identity`

```yaml
spring:
  datasource:
    url: ${IDENTITY_DB_JDBC_URL:jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${IDENTITY_DB_NAME:oralai_identity}}
    username: ${IDENTITY_DB_USER:oralai_identity_user}
    password: ${IDENTITY_DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
    baseline-on-migrate: false
    locations: classpath:db/migration
    schemas: public
    table: flyway_schema_history
    validate-on-migrate: true
```

### 6.3 `academic-service`

- **Database Name:** `oralai_academic`
- **Username:** `oralai_academic_user` (`${ACADEMIC_DB_USER:oralai_academic_user}`)
- **Password:** `${ACADEMIC_DB_PASSWORD}`
- **JDBC URL (Host):** `jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${ACADEMIC_DB_NAME:oralai_academic}`
- **JDBC URL (Container):** `jdbc:postgresql://postgres:5432/oralai_academic`

```yaml
spring:
  datasource:
    url: ${ACADEMIC_DB_JDBC_URL:jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${ACADEMIC_DB_NAME:oralai_academic}}
    username: ${ACADEMIC_DB_USER:oralai_academic_user}
    password: ${ACADEMIC_DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
    baseline-on-migrate: false
    locations: classpath:db/migration
    schemas: public
    table: flyway_schema_history
    validate-on-migrate: true
```

### 6.4 `exam-service`

- **Database Name:** `oralai_exam`
- **Username:** `oralai_exam_user` (`${EXAM_DB_USER:oralai_exam_user}`)
- **Password:** `${EXAM_DB_PASSWORD}`
- **JDBC URL (Host):** `jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${EXAM_DB_NAME:oralai_exam}`
- **JDBC URL (Container):** `jdbc:postgresql://postgres:5432/oralai_exam`

```yaml
spring:
  datasource:
    url: ${EXAM_DB_JDBC_URL:jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${EXAM_DB_NAME:oralai_exam}}
    username: ${EXAM_DB_USER:oralai_exam_user}
    password: ${EXAM_DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
    baseline-on-migrate: false
    locations: classpath:db/migration
    schemas: public
    table: flyway_schema_history
    validate-on-migrate: true
```

### 6.5 `submission-service`

- **Database Name:** `oralai_submission`
- **Username:** `oralai_submission_user` (`${SUBMISSION_DB_USER:oralai_submission_user}`)
- **Password:** `${SUBMISSION_DB_PASSWORD}`
- **JDBC URL (Host):** `jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${SUBMISSION_DB_NAME:oralai_submission}`
- **JDBC URL (Container):** `jdbc:postgresql://postgres:5432/oralai_submission`

```yaml
spring:
  datasource:
    url: ${SUBMISSION_DB_JDBC_URL:jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${SUBMISSION_DB_NAME:oralai_submission}}
    username: ${SUBMISSION_DB_USER:oralai_submission_user}
    password: ${SUBMISSION_DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
    baseline-on-migrate: false
    locations: classpath:db/migration
    schemas: public
    table: flyway_schema_history
    validate-on-migrate: true
```

### 6.6 `scoring-service`

- **Database Name:** `oralai_scoring`
- **Username:** `oralai_scoring_user` (`${SCORING_DB_USER:oralai_scoring_user}`)
- **Password:** `${SCORING_DB_PASSWORD}`
- **JDBC URL (Host):** `jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${SCORING_DB_NAME:oralai_scoring}`
- **JDBC URL (Container):** `jdbc:postgresql://postgres:5432/oralai_scoring`

```yaml
spring:
  datasource:
    url: ${SCORING_DB_JDBC_URL:jdbc:postgresql://${POSTGRES_HOST:localhost}:${POSTGRES_PORT:5432}/${SCORING_DB_NAME:oralai_scoring}}
    username: ${SCORING_DB_USER:oralai_scoring_user}
    password: ${SCORING_DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
    baseline-on-migrate: false
    locations: classpath:db/migration
    schemas: public
    table: flyway_schema_history
    validate-on-migrate: true
```

### 6.7 `api-gateway` & `ai-core`

- **`api-gateway`**: Does **not** own a PostgreSQL database, JDBC datasource, or Flyway configuration. When distributed rate limiting or response caching is added, connect to Redis via `${REDIS_HOST:localhost}` (or `redis` in containers), port `${REDIS_PORT:6379}`, and password `${REDIS_PASSWORD}`.
- **`ai-core`**: Does **not** connect to any Java service PostgreSQL database. Communicates via documented HTTP APIs and connects to MinIO (`${MINIO_ENDPOINT:http://localhost:9000}` on host, `http://minio:9000` in containers) and Redis (`${REDIS_HOST:localhost}` / `redis:6379`) when required.
