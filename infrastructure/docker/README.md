# ORALAI Local Docker Infrastructure

This directory contains the Docker initialization scripts and operational guide for the shared local development infrastructure defined in [`docker-compose.yml`](../../../docker-compose.yml).

## Services & Pinned Images

| Service | Container Name | Image (Pinned) | Container Port(s) | Host Loopback Binding | Volume |
| --- | --- | --- | --- | --- | --- |
| PostgreSQL | `oralai-postgres` | `postgres:17.12-alpine` | `5432` | `127.0.0.1:${POSTGRES_PORT:-5432}` | `oralai_postgres_data` |
| Redis | `oralai-redis` | `redis:7.4.12-alpine` | `6379` | `127.0.0.1:${REDIS_PORT:-6379}` | `oralai_redis_data` |
| MinIO | `oralai-minio` | `pgsty/minio:RELEASE.2026-08-04T00-00-00Z` | `9000` (API), `9001` (Console) | `127.0.0.1:${MINIO_API_PORT:-9000}`, `127.0.0.1:${MINIO_CONSOLE_PORT:-9001}` | `oralai_minio_data` |

> [!NOTE]
> All image tags are explicitly pinned; `latest` tags are prohibited.
> Because upstream `minio/minio` (Docker Hub) and `quay.io/minio/minio` were withdrawn/restricted from public anonymous pulls in September 2026 and `quay.io/minio/aistor/minio` requires a license file at startup, this stack pins `pgsty/minio:RELEASE.2026-08-04T00-00-00Z`—an open-source MinIO build with security fixes and the full Web Console enabled.

## Prerequisites

- Docker Engine with Docker Compose v2+.
- Ports `5432`, `6379`, `9000`, and `9001` available on `127.0.0.1` (or overridden in `.env`).

## Quick Start

Run all commands from the repository root (`oralai-platform/`):

1. Create your local environment file from [`.env.example`](../../../.env.example):

   ```shell
   cp .env.example .env
   ```

   Review `.env` and set non-default local passwords if desired. Never commit `.env`.

2. Validate the resolved Compose configuration:

   ```shell
   docker compose config
   ```

3. Start all infrastructure services in the background:

   ```shell
   docker compose up -d
   ```

4. Check container and health status:

   ```shell
   docker compose ps
   ```

## Networking & Endpoints

All services attach to the shared bridge network `oralai-network`:

- **Container-to-container communication** (any service running inside `oralai-network`) must use Compose service DNS names—never `localhost`:
  - PostgreSQL: `postgres:5432`
  - Redis: `redis:6379`
  - MinIO S3 API: `minio:9000`
  - MinIO Console: `minio:9001`
- **Host-to-container communication** (Java services or AI Core running directly on your workstation) uses `127.0.0.1` / `localhost` with the configurable ports in `.env`:
  - PostgreSQL: `localhost:${POSTGRES_PORT}` (default `5432`)
  - Redis: `localhost:${REDIS_PORT}` (default `6379`)
  - MinIO S3 API: `http://localhost:${MINIO_API_PORT}` (default `9000`)
  - MinIO Console: `http://localhost:${MINIO_CONSOLE_PORT}` (default `9001`)

## PostgreSQL Initialization Behavior & Safe Fresh Recreation

> [!IMPORTANT]
> The initialization script [`01-init-databases.sh`](./postgres/init/01-init-databases.sh) mounted at `/docker-entrypoint-initdb.d/` runs **only when the PostgreSQL data directory (`/var/lib/postgresql/data`) is empty on first initialization**.
> If `oralai_postgres_data` already exists, changing credentials or editing scripts in `infrastructure/docker/postgres/init/` will **not** automatically re-run initialization.

### Normal Stop / Start (Preserves All Data)

```shell
docker compose stop       # stops containers without removing them
docker compose down       # stops and removes containers/network, preserves named volumes
docker compose up -d      # starts containers with existing volumes intact
```

### Safely Recreate a Fresh PostgreSQL Environment

Before wiping any volume, verify whether existing data needs to be preserved:

1. **Back up existing databases first** (if there is any valuable local data):

   ```shell
   mkdir -p backups
   docker compose exec -T postgres sh -c 'PGPASSWORD="$POSTGRES_PASSWORD" pg_dumpall -U "$POSTGRES_USER"' > "backups/oralai-pg-$(date +%Y%m%d-%H%M%S).sql"
   ```

2. **Target only the PostgreSQL volume** so you do not accidentally delete Redis or MinIO object data:

   ```shell
   docker compose stop postgres
   docker compose rm -f postgres
   docker volume rm oralai_postgres_data
   docker compose up -d postgres
   ```

3. **Full infrastructure reset (destructive — deletes Postgres, Redis, and MinIO volumes)**:

   Only run `docker compose down -v` when you intentionally want to discard **all** local databases, Redis cache data, and MinIO objects:

   ```shell
   docker compose down -v
   docker compose up -d
   ```

### Updating Credentials or Adding Roles Without Wiping Data

If you only need to rotate a password or re-apply privileges on an existing volume without deleting data, run `psql` as the initialization administrator:

```shell
docker compose exec postgres sh -c 'PGPASSWORD="$POSTGRES_PASSWORD" psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "\du" -c "\l"'
```

## Verification Commands

### 1. PostgreSQL Readiness, Databases, and Users

```shell
docker compose exec postgres sh -c 'pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB" -h 127.0.0.1'
docker compose exec postgres sh -c 'PGPASSWORD="$POSTGRES_PASSWORD" psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "\l+" -c "\du"'
```

### 2. PostgreSQL Cross-Database Isolation Test

Authorized connection succeeds; cross-service connection must fail with `permission denied for database`:

```shell
# Succeeds: identity user -> oralai_identity
docker compose exec -T postgres sh -c 'PGPASSWORD="$IDENTITY_DB_PASSWORD" psql -h 127.0.0.1 -U "$IDENTITY_DB_USER" -d "$IDENTITY_DB_NAME" -c "SELECT current_database(), current_user;"'

# Fails (expected): identity user -> oralai_academic
docker compose exec -T postgres sh -c 'PGPASSWORD="$IDENTITY_DB_PASSWORD" psql -h 127.0.0.1 -U "$IDENTITY_DB_USER" -d "$ACADEMIC_DB_NAME" -c "SELECT 1;"'
```

### 3. Redis Connectivity & Auth Check

```shell
# Unauthenticated request must fail with NOAUTH
docker compose exec -T redis redis-cli -h 127.0.0.1 ping

# Authenticated request must return PONG
docker compose exec -T redis sh -c 'REDISCLI_AUTH="$REDIS_PASSWORD" redis-cli -h 127.0.0.1 ping'
```

### 4. MinIO Health Check

```shell
curl -fsS -i "http://127.0.0.1:${MINIO_API_PORT:-9000}/minio/health/live"
curl -fsS -i "http://127.0.0.1:${MINIO_API_PORT:-9000}/minio/health/ready"
```

## Security Notes

- Do **not** commit `.env` or put real/production secrets in `.env.example`.
- Do **not** configure microservices to use `POSTGRES_ADMIN_USER`; each service has its own least-privilege database user.
- Redis is a cache and ephemeral infrastructure component—never treat it as a system of record.
- Host ports bind only to `127.0.0.1` so local infrastructure is not exposed on external network interfaces.
