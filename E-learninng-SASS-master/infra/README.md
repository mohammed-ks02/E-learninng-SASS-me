# School SaaS Infra

This folder contains the local infrastructure baseline for the Sprint 1 demo.

## Prerequisites

- Docker 24+
- Docker Compose v2
- Free local ports for PostgreSQL, Keycloak, Kafka, Redis, and MinIO

## Demo Env

Generate a gitignored local env and Keycloak import before starting anything:

```powershell
powershell -ExecutionPolicy Bypass -File infra/scripts/generate-dev-env.ps1
```

Linux/macOS:

```bash
bash infra/scripts/generate-dev-env.sh
```

`infra/.env` is the source of truth for local infra credentials. The tracked
`infra/.env.example` contains deterministic local-only defaults; they are not
production secrets.

Important variables:

- `INTERNAL_SERVICE_CLIENT_SECRET`: shared Keycloak client secret used by confidential service clients
- `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_HOST_PORT`, and `POSTGRES_CONTAINER_PORT`: PostgreSQL connection and publish settings for local infra
- `DB_HOST`, `DB_PORT`, `DB_USER`, and `DB_PASS`: application connection source of truth for local Spring Boot services
- `KEYCLOAK_ADMIN_PASSWORD`, `DEMO_USER_PASSWORD`, and `MINIO_ROOT_PASSWORD`: local-only demo credentials
- `SCHOOL_KAFKA_ENABLED`: app-level Kafka toggle for demo mode
  Keep this `false` for Sprint 1 demos so audit stays on the synchronous HTTP path only.
- `KAFKA_BOOTSTRAP_SERVERS`: broker address when Kafka is enabled

The recommended demo baseline keeps `SCHOOL_KAFKA_ENABLED=false` for a more predictable local run.
See `../docs/SECURITY_SECRETS.md` for the full production and per-service secret matrix.

PostgreSQL applies `POSTGRES_USER` and `POSTGRES_PASSWORD` only the first time
the `postgres_data` volume is initialized. If the values in `infra/.env` change
after that, the container can be healthy while TCP password authentication fails
with SQL State `28P01`. The same symptom can happen if another PostgreSQL
process owns the configured host port. Reset local infra data explicitly:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/reset-local-infra.ps1
```

Linux/macOS:

```bash
bash scripts/reset-local-infra.sh
```

Add `-RegenerateEnv` or `--regenerate-env` only when you also want to rewrite
`infra/.env` back to the documented local defaults.

## Start Infra

```powershell
powershell -ExecutionPolicy Bypass -File infra/scripts/generate-dev-env.ps1
docker compose --env-file infra/.env -f infra/docker-compose.yml up -d
```

For the full backend demo, prefer `scripts/start-demo.ps1` or
`scripts/start-demo.sh`; they verify PostgreSQL TCP auth and every Spring Boot
health endpoint instead of relying on container readiness alone.

## Demo Smoke

The canonical Sprint 1 smoke path assumes infra and all Spring Boot apps are already running.

Run it with:

```powershell
mvn -pl tests/smoke -Prun-smoke test
```

See `tests/smoke/README.md` for preconditions and optional overrides.

## Useful Endpoints

- Keycloak Admin: http://localhost:8080/admin
- MinIO Console: http://localhost:9001
- Gateway health: http://localhost:8090/actuator/health

## Backup and Restore

Use `infra/scripts/backup.sh`, `infra/scripts/restore.sh`, and `infra/scripts/test-restore.sh` for PostgreSQL and MinIO. See `docs/BACKUP_RESTORE.md` for the runbook.

## Notes

- Internal `/internal/**` endpoints now require JWT service tokens with `ROLE_INTERNAL_SERVICE`.
- With `SCHOOL_KAFKA_ENABLED=false`, services still write audit synchronously over HTTP, while outbox publishing and the audit Kafka consumer stay disabled to avoid duplicate audit rows in demo mode.
- Keep `SCHOOL_KAFKA_ENABLED=false` for the full demo run. Turning it on later against the same data can publish previously queued outbox events.
- `scripts/run-p1-smoke.ps1` now loads the same env file before starting jars.
