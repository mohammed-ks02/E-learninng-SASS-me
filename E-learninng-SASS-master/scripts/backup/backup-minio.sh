#!/usr/bin/env bash
set -euo pipefail

# backup-minio.sh
# Backup MinIO buckets to local filesystem using MinIO Client (mc).
# Usage:
#   BACKUP_DIR=./backups/minio-$(date +%s) ./scripts/backup/backup-minio.sh
# Environment variables (defaults):
#   MINIO_ENDPOINT=http://127.0.0.1:9000
#   MINIO_ACCESS_KEY=
#   MINIO_SECRET_KEY=
#   MINIO_BUCKETS=school-media
#   BACKUP_DIR=./backups/minio-<timestamp>

: "${MINIO_ENDPOINT:=http://127.0.0.1:9000}"
: "${MINIO_BUCKETS:=school-media}"
: "${BACKUP_DIR:=./backups/minio-$(date +%Y%m%d%H%M%S)}"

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

mkdir -p "$BACKUP_DIR"

# configure alias
MC_ALIAS="localminio"
echo "Setting mc alias $MC_ALIAS -> $MINIO_ENDPOINT"
mc alias set "$MC_ALIAS" "$MINIO_ENDPOINT" "$MINIO_ACCESS_KEY" "$MINIO_SECRET_KEY" >/dev/null

IFS=',' read -r -a BUCKETS <<<"$MINIO_BUCKETS"
for b in "${BUCKETS[@]}"; do
  echo "Backing up bucket: $b"
  target="$BACKUP_DIR/$b"
  mkdir -p "$target"
  mc mirror --overwrite "$MC_ALIAS/$b" "$target"

  # collect stats
  count=$(mc find "$MC_ALIAS/$b" --recursive | wc -l || true)
  bytes=$(mc du --summarize "$MC_ALIAS/$b" | awk '{print $1" "$2" "$3}' || true)
  echo "bucket=$b objects=$count size=$bytes" >>"$BACKUP_DIR/manifest.txt"
done

echo "MinIO backup complete -> $BACKUP_DIR"
ls -lh "$BACKUP_DIR"
