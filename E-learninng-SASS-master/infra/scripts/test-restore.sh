#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
ENV_FILE="${REPO_ROOT}/infra/.env"

if [ -f "${ENV_FILE}" ]; then
  # shellcheck disable=SC1090
  source "${ENV_FILE}"
fi

POSTGRES_USER="${POSTGRES_USER:?POSTGRES_USER is required}"
MINIO_ROOT_USER="${MINIO_ROOT_USER:?MINIO_ROOT_USER is required}"
MINIO_ROOT_PASSWORD="${MINIO_ROOT_PASSWORD:?MINIO_ROOT_PASSWORD is required}"
MINIO_BUCKET="${MINIO_BUCKET:-school-media}"

compose() {
  docker compose --env-file "${ENV_FILE}" -f "${REPO_ROOT}/infra/docker-compose.yml" "$@"
}

echo "=== Backup test ==="
bash "${REPO_ROOT}/infra/scripts/backup.sh"
LATEST="$(ls -td "${REPO_ROOT}"/backups/*/ | head -1)"

echo "=== Restore test from ${LATEST} ==="
bash "${REPO_ROOT}/infra/scripts/restore.sh" --yes "${LATEST}"

for DB in tenant_db people_db sis_db learning_db finance_db comm_db audit_db; do
  TABLE_COUNT="$(compose exec -T postgres \
    psql -U "${POSTGRES_USER}" -d "${DB}" -t -c \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='public'" | tr -d '[:space:]')"
  echo "${DB}: ${TABLE_COUNT} tables"
  if [ "${TABLE_COUNT}" -eq 0 ]; then
    echo "FAIL: ${DB} is empty after restore!"
    exit 1
  fi
done

compose run --rm --no-deps --entrypoint /bin/sh minio-init -c '
  set -eu
  mc alias set local http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null
  mc ls "local/$MINIO_BUCKET" >/dev/null
'

echo "=== Restore test PASSED ==="
