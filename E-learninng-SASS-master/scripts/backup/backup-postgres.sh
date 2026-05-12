#!/usr/bin/env bash
set -euo pipefail

# backup-postgres.sh
# Multi-database PostgreSQL backup script suitable for local/demo/staging.
# Defaults match infra/init-postgres.sh created databases.
# Usage:
#   DB_LIST=tenant_db,people_db ./scripts/backup/backup-postgres.sh
# Environment variables (defaults shown):
#   PGHOST=localhost
#   PGPORT=5432
#   PGUSER=postgres
#   PGPASSWORD= (read from infra/.env if present)
#   DB_LIST=tenant_db,people_db,sis_db,learning_db,finance_db,comm_db,audit_db
#   OUTPUT_DIR=./backups/postgres-<timestamp>
#   DOCKER_COMPOSE_FILE=infra/docker-compose.yml

DEFAULT_DB_LIST="tenant_db,people_db,sis_db,learning_db,finance_db,comm_db,audit_db"
: "${DB_LIST:=$DEFAULT_DB_LIST}"
: "${PGHOST:=localhost}"
: "${PGPORT:=5432}"
: "${PGUSER:=postgres}"
: "${OUTPUT_DIR:=./backups/postgres-$(date +%Y%m%d%H%M%S)}"
: "${DOCKER_COMPOSE_FILE:=infra/docker-compose.yml}"

# Load infra/.env if present to pick up POSTGRES_* values
if [ -f infra/.env ]; then
  # shellcheck disable=SC1091
  set -a
  # support CRLF files
  source <(sed -E 's/\r$//' infra/.env)
  set +a
  : "${PGPASSWORD:=${POSTGRES_PASSWORD:-}}"
  : "${PGUSER:=${POSTGRES_USER:-$PGUSER}}"
  : "${PGHOST:=localhost}"
  : "${PGPORT:=5432}"
fi

mkdir -p "$OUTPUT_DIR"

echo "Postgres backup starting: output -> $OUTPUT_DIR"

IFS=',' read -r -a DBS <<<"$DB_LIST"

use_local_pg_dump=true
if ! command -v pg_dump >/dev/null 2>&1; then
  echo "pg_dump not found locally. Will attempt to run pg_dump inside docker container."
  use_local_pg_dump=false
fi

for db in "${DBS[@]}"; do
  out_file="$OUTPUT_DIR/${db}.dump"
  echo "Backing up database: $db -> $out_file"

  if [ "$use_local_pg_dump" = true ]; then
    export PGPASSWORD="${PGPASSWORD:-}"
    pg_dump -h "$PGHOST" -p "$PGPORT" -U "$PGUSER" -F c -b -v -f "$out_file" "$db"
  else
    # run pg_dump inside postgres container and stream to host file
    if [ -f "$DOCKER_COMPOSE_FILE" ]; then
      echo "Using docker compose file: $DOCKER_COMPOSE_FILE"
      docker compose -f "$DOCKER_COMPOSE_FILE" exec -T postgres bash -lc \ 
        "PGPASSWORD=\"${POSTGRES_PASSWORD:-}\" pg_dump -U \"${POSTGRES_USER:-postgres}\" -F c -b -v \"$db\"" >"$out_file"
    else
      echo "No docker compose file found and no local pg_dump available. Aborting." >&2
      exit 1
    fi
  fi

  # basic integrity check: ensure dump file is non-empty and pg_restore can list
  if [ ! -s "$out_file" ]; then
    echo "ERROR: dump file $out_file is empty" >&2
    exit 2
  fi

  if command -v pg_restore >/dev/null 2>&1; then
    if ! pg_restore -l "$out_file" >/dev/null 2>&1; then
      echo "ERROR: pg_restore failed to list $out_file" >&2
      exit 3
    fi
  else
    echo "pg_restore not available locally; skipping pg_restore-based verification for $out_file"
  fi
done

# Dump global roles and other globals
globals_file="$OUTPUT_DIR/globals.sql"
echo "Dumping globals -> $globals_file"
if [ "$use_local_pg_dump" = true ]; then
  export PGPASSWORD="${PGPASSWORD:-}"
  pg_dumpall -h "$PGHOST" -p "$PGPORT" -U "$PGUSER" --globals-only >"$globals_file"
else
  docker compose -f "$DOCKER_COMPOSE_FILE" exec -T postgres bash -lc \ 
    "PGPASSWORD=\"${POSTGRES_PASSWORD:-}\" pg_dumpall -U \"${POSTGRES_USER:-postgres}\" --globals-only" >"$globals_file"
fi

if [ ! -s "$globals_file" ]; then
  echo "WARNING: globals.sql is empty or missing" >&2
fi

# Checksums
checksum_file="$OUTPUT_DIR/checksums.sha256"
echo "Creating checksums -> $checksum_file"
>"$checksum_file"
for f in "$OUTPUT_DIR"/*; do
  if [ -f "$f" ]; then
    if command -v sha256sum >/dev/null 2>&1; then
      sha256sum "$f" >>"$checksum_file"
    elif command -v shasum >/dev/null 2>&1; then
      shasum -a 256 "$f" >>"$checksum_file"
    fi
  fi
done

echo "Backup complete: $OUTPUT_DIR"
echo "Files:"
ls -lh "$OUTPUT_DIR"
