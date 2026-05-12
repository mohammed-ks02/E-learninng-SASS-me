#!/usr/bin/env bash
set -euo pipefail

# restore-postgres.sh
# Restore multi-database PostgreSQL dumps produced by backup-postgres.sh
# Usage:
#   BACKUP_DIR=./backups/postgres-20230401T1234 ./scripts/backup/restore-postgres.sh
# Options/ENV:
#   BACKUP_DIR (required)
#   PGHOST, PGPORT, PGUSER, PGPASSWORD
#   DOCKER_COMPOSE_FILE=infra/docker-compose.yml
#   FORCE=true  # skip confirmation (DANGEROUS)

: "${BACKUP_DIR:=$1}" || true
: "${DOCKER_COMPOSE_FILE:=infra/docker-compose.yml}"

if [ -z "${BACKUP_DIR:-}" ] || [ ! -d "$BACKUP_DIR" ]; then
  echo "Usage: BACKUP_DIR=path_to_backup $0" >&2
  exit 1
fi

# Load infra/.env if present
if [ -f infra/.env ]; then
  set -a
  source <(sed -E 's/\r$//' infra/.env)
  set +a
fi

: "${PGHOST:=localhost}"
: "${PGPORT:=5432}"
: "${PGUSER:=postgres}"

echo "Restore directory: $BACKUP_DIR"
echo "Target PGHOST=$PGHOST PGPORT=$PGPORT PGUSER=$PGUSER"

if [ "${FORCE:-}" != "true" ]; then
  read -r -p "This will overwrite databases on $PGHOST:$PGPORT. Type 'YES' to continue: " ok
  if [ "$ok" != "YES" ]; then
    echo "Aborting"
    exit 2
  fi
fi

use_local_psql=true
if ! command -v psql >/dev/null 2>&1; then
  echo "psql not found locally. Will attempt to run restore inside docker container."
  use_local_psql=false
fi

# Apply globals first (roles, users)
globals_file="$BACKUP_DIR/globals.sql"
if [ -f "$globals_file" ]; then
  echo "Restoring globals from $globals_file"
  if [ "$use_local_psql" = true ]; then
    export PGPASSWORD="${PGPASSWORD:-}"
    psql -h "$PGHOST" -p "$PGPORT" -U "$PGUSER" -f "$globals_file"
  else
    docker compose -f "$DOCKER_COMPOSE_FILE" exec -T postgres bash -lc \ 
      "PGPASSWORD=\"${POSTGRES_PASSWORD:-}\" psql -U \"${POSTGRES_USER:-postgres}\" -f -" <"$globals_file"
  fi
else
  echo "No globals.sql found in backup (skipping role restore)"
fi

# Iterate dump files and restore
for dump in "$BACKUP_DIR"/*.dump; do
  [ -e "$dump" ] || continue
  dbname=$(basename "$dump" .dump)
  echo "Restoring $dbname from $dump"

  if [ "$use_local_psql" = true ]; then
    export PGPASSWORD="${PGPASSWORD:-}"
    # Drop database if exists and recreate (preserves owners via globals restore)
    psql -h "$PGHOST" -p "$PGPORT" -U "$PGUSER" -c "DROP DATABASE IF EXISTS \"$dbname\";"
    psql -h "$PGHOST" -p "$PGPORT" -U "$PGUSER" -c "CREATE DATABASE \"$dbname\";"
    pg_restore -h "$PGHOST" -p "$PGPORT" -U "$PGUSER" -d "$dbname" --no-owner --role="$PGUSER" "$dump"
  else
    # Stream the dump into pg_restore executed inside the container
    docker compose -f "$DOCKER_COMPOSE_FILE" exec -T postgres bash -lc \ 
      "PGPASSWORD=\"${POSTGRES_PASSWORD:-}\" pg_restore --no-owner -d \"$dbname\" -U \"${POSTGRES_USER:-postgres}\" -" <"$dump"
  fi

  # Simple verification: attempt a connection and list tables
  if [ "$use_local_psql" = true ]; then
    psql -h "$PGHOST" -p "$PGPORT" -U "$PGUSER" -d "$dbname" -c "SELECT count(*) FROM information_schema.tables WHERE table_schema='public';"
  else
    docker compose -f "$DOCKER_COMPOSE_FILE" exec -T postgres bash -lc \ 
      "PGPASSWORD=\"${POSTGRES_PASSWORD:-}\" psql -U \"${POSTGRES_USER:-postgres}\" -d \"$dbname\" -c \"SELECT count(*) FROM information_schema.tables WHERE table_schema='public';\""
  fi
done

echo "Restore complete"
