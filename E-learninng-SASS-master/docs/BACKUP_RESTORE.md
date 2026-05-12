# Backup and Restore Runbook

This runbook covers the local Docker Compose deployment and the same logical assets production must protect: all PostgreSQL service databases and the MinIO media bucket.

## Scope

Backed up PostgreSQL databases:

- `tenant_db`
- `people_db`
- `sis_db`
- `learning_db`
- `finance_db`
- `comm_db`
- `audit_db`

Backed up object storage:

- MinIO bucket from `MINIO_BUCKET`

## Backup

Ensure the compose stack is running and `infra/.env` contains the credentials used by the running services.

```bash
bash infra/scripts/backup.sh
```

The script writes a timestamped directory under `backups/` with:

- `postgres/*.dump` custom-format PostgreSQL dumps
- `minio/<bucket>/` mirrored object data
- `manifest.txt`
- `SHA256SUMS`

Use `BACKUP_ROOT=/secure/path` to write outside the repository.

## Restore

Restores are destructive. Stop application services first so no writers are active, then run:

```bash
bash infra/scripts/restore.sh --yes backups/<timestamp>
```

The restore script verifies `SHA256SUMS` when present, recreates each PostgreSQL database, restores the dumps, and mirrors the saved MinIO bucket back with removal enabled so deleted objects do not remain.

## Restore Test

Run a full backup followed by a restore validation:

```bash
bash infra/scripts/test-restore.sh
```

The test confirms restored PostgreSQL schemas are non-empty and the configured MinIO bucket is reachable after restore.

## Production Notes

Store backup output outside the application host, encrypt it at rest, and enforce retention separately from this repository script. Run restore tests on an isolated environment before relying on a backup set for disaster recovery.
