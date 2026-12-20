#!/bin/sh
set -eu

# ------------------------------------------------------------------------------
# ORALAI Platform — PostgreSQL Safe Database & Least-Privilege Role Bootstrap
# ------------------------------------------------------------------------------
# Executes on first initialization of the PostgreSQL data directory via
# /docker-entrypoint-initdb.d/.
#
# Security guarantees:
#   - Uses psql variable binding (`:'var'`) and SQL `format(%I / %L)` to prevent
#     SQL injection regardless of credential characters.
#   - Creates dedicated non-superuser roles (NOSUPERUSER, NOCREATEDB,
#     NOCREATEROLE, NOREPLICATION, NOBYPASSRLS).
#   - Revokes PUBLIC privileges on every database (including admin and template1)
#     and on schema `public` so each service user can access ONLY its own DB.
# ------------------------------------------------------------------------------

: "${POSTGRES_USER:?POSTGRES_USER is required}"
: "${POSTGRES_DB:?POSTGRES_DB is required}"

# Harden cluster-level default databases so service accounts cannot connect to them.
psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_DB" \
  -v admin_db="$POSTGRES_DB" <<'EOSQL'
SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', :'admin_db')
\gexec
REVOKE ALL ON DATABASE postgres FROM PUBLIC;
REVOKE ALL ON DATABASE template1 FROM PUBLIC;
EOSQL

init_service_database() {
  db_name="$1"
  db_user="$2"
  db_password="$3"

  if [ -z "$db_name" ] || [ -z "$db_user" ] || [ -z "$db_password" ]; then
    echo "ERROR: Service database name, username, and password must be non-empty." >&2
    exit 1
  fi

  echo "Initializing isolated database '${db_name}' for role '${db_user}'..."

  psql -v ON_ERROR_STOP=1 \
    --username "$POSTGRES_USER" \
    --dbname "$POSTGRES_DB" \
    -v db_name="$db_name" \
    -v db_user="$db_user" \
    -v db_password="$db_password" <<'EOSQL'
SELECT format(
  'CREATE ROLE %I WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE INHERIT NOREPLICATION NOBYPASSRLS PASSWORD %L',
  :'db_user',
  :'db_password'
)
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'db_user')
\gexec

SELECT format(
  'ALTER ROLE %I WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE INHERIT NOREPLICATION NOBYPASSRLS PASSWORD %L',
  :'db_user',
  :'db_password'
)
\gexec

SELECT format(
  'CREATE DATABASE %I WITH OWNER = %I ENCODING = %L LOCALE_PROVIDER = %L BUILTIN_LOCALE = %L TEMPLATE = template0',
  :'db_name',
  :'db_user',
  'UTF8',
  'builtin',
  'C.UTF-8'
)
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db_name')
\gexec

SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', :'db_name')
\gexec

SELECT format('GRANT ALL PRIVILEGES ON DATABASE %I TO %I', :'db_name', :'db_user')
\gexec

\connect :"db_name"

REVOKE ALL ON SCHEMA public FROM PUBLIC;

SELECT format('ALTER SCHEMA public OWNER TO %I', :'db_user')
\gexec

SELECT format('GRANT ALL PRIVILEGES ON SCHEMA public TO %I', :'db_user')
\gexec
EOSQL
}

init_service_database \
  "${IDENTITY_DB_NAME:?IDENTITY_DB_NAME is required}" \
  "${IDENTITY_DB_USER:?IDENTITY_DB_USER is required}" \
  "${IDENTITY_DB_PASSWORD:?IDENTITY_DB_PASSWORD is required}"

init_service_database \
  "${ACADEMIC_DB_NAME:?ACADEMIC_DB_NAME is required}" \
  "${ACADEMIC_DB_USER:?ACADEMIC_DB_USER is required}" \
  "${ACADEMIC_DB_PASSWORD:?ACADEMIC_DB_PASSWORD is required}"

init_service_database \
  "${EXAM_DB_NAME:?EXAM_DB_NAME is required}" \
  "${EXAM_DB_USER:?EXAM_DB_USER is required}" \
  "${EXAM_DB_PASSWORD:?EXAM_DB_PASSWORD is required}"

init_service_database \
  "${SUBMISSION_DB_NAME:?SUBMISSION_DB_NAME is required}" \
  "${SUBMISSION_DB_USER:?SUBMISSION_DB_USER is required}" \
  "${SUBMISSION_DB_PASSWORD:?SUBMISSION_DB_PASSWORD is required}"

init_service_database \
  "${SCORING_DB_NAME:?SCORING_DB_NAME is required}" \
  "${SCORING_DB_USER:?SCORING_DB_USER is required}" \
  "${SCORING_DB_PASSWORD:?SCORING_DB_PASSWORD is required}"

echo "ORALAI PostgreSQL initialization complete: 5 isolated databases and roles ready."
