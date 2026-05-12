#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
ENV_FILE="${ENV_FILE:-${REPO_ROOT}/infra/.env}"
COMPOSE_FILE="${REPO_ROOT}/infra/docker-compose.yml"
ASSUME_YES=false

while [ $# -gt 0 ]; do
  case "$1" in
    --yes)
      ASSUME_YES=true
      shift
      ;;
    -*)
      echo "Unknown argument: $1" >&2
      exit 1
      ;;
    *)
      BACKUP_DIR="${1}"
      shift
      ;;
  esac
done

: "${BACKUP_DIR:=}"

if [ -f "${ENV_FILE}" ]; then
  # shellcheck disable=SC1090
  source "${ENV_FILE}"
fi

if [ -z "${BACKUP_DIR}" ]; then
  echo "Usage: $0 [--yes] <backup-dir>" >&2
  exit 1
fi

require_env() {
  local name="$1"
  local value="${!name:-}"
  if [ -z "${value}" ]; then
    echo "Missing required environment variable: ${name}" >&2
    exit 1
  fi
}

compose() {
  if [ -f "${ENV_FILE}" ]; then
    docker compose --env-file "${ENV_FILE}" -f "${COMPOSE_FILE}" "$@"
  else
    docker compose -f "${COMPOSE_FILE}" "$@"
  fi
}

require_env POSTGRES_USER
require_env MINIO_ROOT_USER
require_env MINIO_ROOT_PASSWORD
MINIO_BUCKET="${MINIO_BUCKET:-school-media}"

if [[ "${BACKUP_DIR}" != /* ]]; then
  BACKUP_DIR="${REPO_ROOT}/${BACKUP_DIR}"
fi

POSTGRES_BACKUP_DIR="${BACKUP_DIR}/postgres"
MINIO_BACKUP_DIR="${BACKUP_DIR}/minio"

if [ ! -d "${POSTGRES_BACKUP_DIR}" ]; then
  echo "Missing PostgreSQL backup directory: ${POSTGRES_BACKUP_DIR}" >&2
  exit 1
fi

if [ -f "${BACKUP_DIR}/SHA256SUMS" ]; then
  (cd "${BACKUP_DIR}" && sha256sum -c SHA256SUMS)
fi

if [ "${ASSUME_YES}" != true ] && [ "${CONFIRM_RESTORE:-}" != "yes" ]; then
  echo "Restore is destructive. Re-run with --yes or set CONFIRM_RESTORE=yes." >&2
  exit 1
fi

DATABASES=(tenant_db people_db sis_db learning_db finance_db comm_db audit_db)
for DB in "${DATABASES[@]}"; do
  DUMP_FILE="${POSTGRES_BACKUP_DIR}/${DB}.dump"
  if [ ! -s "${DUMP_FILE}" ]; then
    echo "Missing dump file: ${DUMP_FILE}"
    exit 1
  fi
  echo "Restoring ${DB} from ${DUMP_FILE}..."
  compose exec -T postgres psql -U "${POSTGRES_USER}" -d postgres -v "db=${DB}" -c \
    "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = :'db' AND pid <> pg_backend_pid();" >/dev/null
  compose exec -T postgres dropdb -U "${POSTGRES_USER}" --if-exists "${DB}"
  compose exec -T postgres createdb -U "${POSTGRES_USER}" "${DB}"
  compose exec -T postgres pg_restore -U "${POSTGRES_USER}" --no-owner -d "${DB}" < "${DUMP_FILE}"
  echo "  -> ${DB} restored"
done

if [ -d "${MINIO_BACKUP_DIR}/${MINIO_BUCKET}" ]; then
  echo "Restoring MinIO bucket ${MINIO_BUCKET}..."
  compose run --rm --no-deps --entrypoint /bin/sh -v "${MINIO_BACKUP_DIR}:/backup" minio-init -c '
    set -eu
    mc alias set local http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null
    mc mb --ignore-existing "local/$MINIO_BUCKET" >/dev/null
    mc mirror --overwrite --remove "/backup/$MINIO_BUCKET" "local/$MINIO_BUCKET"
  '
  echo "  -> MinIO bucket restored"
else
  echo "No MinIO payload found for bucket ${MINIO_BUCKET}; skipping object restore."
fi

echo "Restore complete."
