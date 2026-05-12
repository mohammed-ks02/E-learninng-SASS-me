#!/usr/bin/env bash
set -euo pipefail

# restore-minio.sh
# Restore MinIO bucket backups created by backup-minio.sh
# Usage:
#   BACKUP_DIR=./backups/minio-... ./scripts/backup/restore-minio.sh
# Environment:
#   MINIO_ENDPOINT, MINIO_ACCESS_KEY, MINIO_SECRET_KEY
#   FORCE=true to skip confirmation

: "${BACKUP_DIR:=$1}" || true
: "${MINIO_ENDPOINT:=http://127.0.0.1:9000}"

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

: "${MINIO_ACCESS_KEY:=${MINIO_ROOT_USER:-}}"
: "${MINIO_SECRET_KEY:=${MINIO_ROOT_PASSWORD:-}}"

if ! command -v mc >/dev/null 2>&1; then
  echo "mc (MinIO client) not found. Install from https://min.io/download#/"
  exit 1
fi

MC_ALIAS="localminio"
mc alias set "$MC_ALIAS" "$MINIO_ENDPOINT" "$MINIO_ACCESS_KEY" "$MINIO_SECRET_KEY" >/dev/null

if [ "${FORCE:-}" != "true" ]; then
  read -r -p "This will overwrite buckets on $MINIO_ENDPOINT. Type 'YES' to continue: " ok
  if [ "$ok" != "YES" ]; then
    echo "Aborting"
    exit 2
  fi
fi

for dir in "$BACKUP_DIR"/*; do
  [ -d "$dir" ] || continue
  bucket=$(basename "$dir")
  echo "Restoring bucket $bucket from $dir"
  mc mirror --overwrite "$dir" "$MC_ALIAS/$bucket"
done

echo "MinIO restore complete"
