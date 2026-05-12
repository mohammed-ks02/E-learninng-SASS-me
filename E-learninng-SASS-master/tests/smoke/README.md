# Smoke Tests

This module contains the MVP demo scenario smoke test.

## Preconditions

Start these before running the smoke test:

1. Infra from `infra/docker-compose.yml`
2. `tenant-service`
3. `people-service`
4. `sis-service`
5. `learning-service`
6. `finance-service`
7. `comm-service`
8. `audit-service`
9. `gateway`

The canonical demo baseline is:

- `SCHOOL_KAFKA_ENABLED=false`
- gateway on `http://localhost:8090`
- Keycloak on `http://localhost:8080`
- PostgreSQL on `localhost:15432`
- local `DB_HOST=127.0.0.1`, `DB_PORT=15432`, `DB_USER`, `DB_PASS` in `infra/.env`
- local `DEMO_USER_PASSWORD`, `KEYCLOAK_ADMIN_PASSWORD`, and `POSTGRES_PASSWORD` in `infra/.env`

The test reads settings in this order:

1. JVM `-D...` properties
2. process environment variables
3. `infra/.env`
4. `infra/.env.example` for non-secret localhost defaults
5. built-in localhost defaults for non-secret ports and URLs

## Run

```powershell
mvn -pl tests/smoke -Prun-smoke test
```

All-in-one helper:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/run-p1-smoke.ps1
```

The helper checks PostgreSQL, Keycloak, gateway, and each backend service first.
If the stack is already healthy, it reuses it and runs only the Maven smoke. If
some apps are missing, it starts only those apps one at a time and waits for
each health endpoint before moving to the next one.

## Optional Overrides

Use these only if your local demo stack is not on the default ports:

```powershell
mvn -pl tests/smoke -Prun-smoke "-DSMOKE_GATEWAY_BASE_URL=http://localhost:8091" "-DSMOKE_KEYCLOAK_BASE_URL=http://localhost:8080" "-DSMOKE_POSTGRES_HOST=127.0.0.1" "-DSMOKE_POSTGRES_PORT=15433" test
```

## Notes

- The smoke module is skipped by default in normal Maven runs. Use `-Prun-smoke` to execute it intentionally.
- `scripts/run-p1-smoke.ps1` resolves PostgreSQL host/port from `SMOKE_POSTGRES_*` first, then `DB_HOST`/`DB_PORT`, then local defaults.
- On memory-constrained machines, prefer `scripts/start-demo.ps1 -SkipBuild` first, then rerun `scripts/run-p1-smoke.ps1` so it can use reuse mode. If jars are missing or stale after code/config changes, run `scripts/start-demo.ps1` once without `-SkipBuild`.
