#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
ENV_FILE="${ENV_FILE:-${REPO_ROOT}/infra/.env}"
COMPOSE_FILE="${REPO_ROOT}/infra/docker-compose.yml"

if [ -f "${ENV_FILE}" ]; then
  # shellcheck disable=SC1090
  source "${ENV_FILE}"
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

TIMESTAMP="$(date +%Y%m%d_%H%M%S)"
BACKUP_ROOT="${BACKUP_ROOT:-${REPO_ROOT}/backups}"
BACKUP_DIR="${BACKUP_ROOT}/${TIMESTAMP}"
POSTGRES_BACKUP_DIR="${BACKUP_DIR}/postgres"
MINIO_BACKUP_DIR="${BACKUP_DIR}/minio"
mkdir -p "${POSTGRES_BACKUP_DIR}" "${MINIO_BACKUP_DIR}"

DATABASES=(tenant_db people_db sis_db learning_db finance_db comm_db audit_db)
for DB in "${DATABASES[@]}"; do
  echo "Backing up ${DB}..."
  compose exec -T postgres pg_dump -U "${POSTGRES_USER}" -Fc "${DB}" > "${POSTGRES_BACKUP_DIR}/${DB}.dump"
  echo "  -> ${POSTGRES_BACKUP_DIR}/${DB}.dump ($(du -h "${POSTGRES_BACKUP_DIR}/${DB}.dump" | cut -f1))"
done

echo "Backing up MinIO bucket ${MINIO_BUCKET}..."
compose run --rm --no-deps --entrypoint /bin/sh -v "${MINIO_BACKUP_DIR}:/backup" minio-init -c '
  set -eu
  mc alias set local http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null
  mc mb --ignore-existing "local/$MINIO_BUCKET" >/dev/null
  mc mirror "local/$MINIO_BUCKET" "/backup/$MINIO_BUCKET"
'

cat > "${BACKUP_DIR}/manifest.txt" <<EOF
created_at=${TIMESTAMP}
postgres_databases=${DATABASES[*]}
minio_bucket=${MINIO_BUCKET}
EOF

(
  cd "${BACKUP_DIR}"
  find . -type f ! -name SHA256SUMS -print0 | sort -z | xargs -0 sha256sum > SHA256SUMS
)

echo "Backup complete: ${BACKUP_DIR}"
