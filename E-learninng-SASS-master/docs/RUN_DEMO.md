# Run Demo

## Prerequisites

- Java 21
- Maven 3.9+
- Docker 24+
- Docker Compose v2
- Free local ports:
  - `15432` PostgreSQL
  - `8080` Keycloak
  - `6379` Redis
  - `9000` and `9001` MinIO
  - `9092` Kafka
  - `8090` gateway
  - `8081` to `8087` services

## Demo Env

Generate the local env file and Keycloak import first:

```powershell
powershell -ExecutionPolicy Bypass -File infra/scripts/generate-dev-env.ps1
```

The generated `infra/.env` file is the source of truth for local runs. The
tracked `infra/.env.example` contains deterministic local-only defaults so a new
clone does not silently invent a different PostgreSQL password.

Demo-critical variables:

- `POSTGRES_USER` and `POSTGRES_PASSWORD` from `infra/.env`
- `POSTGRES_HOST_PORT=15432` and `POSTGRES_CONTAINER_PORT=5432`
- `DB_HOST=127.0.0.1` and `DB_PORT=15432` from `infra/.env`
- `DB_USER` and `DB_PASS` from `infra/.env`
- `KEYCLOAK_ADMIN_PASSWORD` from `infra/.env`
- `INTERNAL_SERVICE_CLIENT_SECRET` from `infra/.env`
- `DEMO_USER_PASSWORD` from `infra/.env`
- `MINIO_ROOT_PASSWORD` from `infra/.env`
- `SCHOOL_KAFKA_ENABLED=false`
- `KEYCLOAK_ISSUER_URI=http://localhost:8080/realms/school-saas`
- `GATEWAY_PORT=8090`
- `TENANT_SERVICE_URI=http://localhost:8081`
- `FINANCE_SERVICE_URI=http://localhost:8082`
- `PEOPLE_SERVICE_URI=http://localhost:8083`
- `SIS_SERVICE_URI=http://localhost:8084`
- `LEARNING_SERVICE_URI=http://localhost:8085`
- `COMM_SERVICE_URI=http://localhost:8086`
- `AUDIT_SERVICE_URI=http://localhost:8087`

Keep `SCHOOL_KAFKA_ENABLED=false` for Sprint 1 demo mode.
See `SECURITY_SECRETS.md` for the full required environment variable list and production secret policy.

Do not change `POSTGRES_USER` or `POSTGRES_PASSWORD` after PostgreSQL has
initialized its Docker volume unless you also reset the local infra volume.
PostgreSQL applies those variables only when the data directory is first
created. The local Spring Boot apps use `DB_HOST`/`DB_PORT` as the connection
source of truth, so `DB_HOST`/`DB_PORT` must match the published host port from
`POSTGRES_HOST_PORT`.

## Recommended Startup

The simplest full-stack path is:

```powershell
.\scripts\start-demo.ps1
```

Linux/macOS:

```bash
bash scripts/start-demo.sh
```

These helpers:

- start infra from `infra/docker-compose.yml`
- build the application jars
- start `gateway` and all business services
- verify PostgreSQL TCP authentication with the same credentials used by the apps
- wait for every service health endpoint and fail if any service exits or stays down

Use `-SkipBuild` or `--skip-build` if the jars are already current.

## PostgreSQL Credential Drift

If `start-demo` reports that PostgreSQL is reachable but rejects the credentials
from `infra/.env`, the named Docker volume was initialized with older
PostgreSQL credentials, or another PostgreSQL process owns the configured host
port. The default local port is `15432` to avoid common local installs on
`5432`.

Reset local infra data explicitly:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/reset-local-infra.ps1
```

Linux/macOS:

```bash
bash scripts/reset-local-infra.sh
```

To also rewrite `infra/.env` back to the documented local defaults:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/reset-local-infra.ps1 -RegenerateEnv
```

```bash
bash scripts/reset-local-infra.sh --regenerate-env
```

Keeping existing local data requires restoring the original `infra/.env` values
that created the volume or changing the database user's password manually.

## Manual Fallback

Start infra only:

```powershell
docker compose --env-file infra/.env -f infra/docker-compose.yml up -d
```

Build jars:

```powershell
mvn -DskipTests -DskipSmokeTests=true package
```

Start each module in a separate terminal from the repo root:

```powershell
java -jar services/audit-service/target/audit-service-0.0.1-SNAPSHOT.jar
java -jar services/tenant-service/target/tenant-service-0.0.1-SNAPSHOT.jar
java -jar services/people-service/target/people-service-0.0.1-SNAPSHOT.jar
java -jar services/sis-service/target/sis-service-0.0.1-SNAPSHOT.jar
java -jar services/learning-service/target/learning-service-0.0.1-SNAPSHOT.jar
java -jar services/finance-service/target/finance-service-0.0.1-SNAPSHOT.jar
java -jar services/comm-service/target/comm-service-0.0.1-SNAPSHOT.jar
java -jar gateway/target/gateway-0.0.1-SNAPSHOT.jar
```

## Verify Health

Infra:

```powershell
Invoke-WebRequest http://localhost:8080/realms/school-saas/.well-known/openid-configuration | Select-Object -ExpandProperty StatusCode
Invoke-WebRequest http://localhost:9000/minio/health/live | Select-Object -ExpandProperty StatusCode
```

Gateway:

```powershell
Invoke-WebRequest http://localhost:8090/actuator/health | Select-Object -ExpandProperty Content
```

Services:

```powershell
Invoke-WebRequest http://localhost:8081/actuator/health | Select-Object -ExpandProperty Content
Invoke-WebRequest http://localhost:8082/actuator/health | Select-Object -ExpandProperty Content
Invoke-WebRequest http://localhost:8083/actuator/health | Select-Object -ExpandProperty Content
Invoke-WebRequest http://localhost:8084/actuator/health | Select-Object -ExpandProperty Content
Invoke-WebRequest http://localhost:8085/actuator/health | Select-Object -ExpandProperty Content
Invoke-WebRequest http://localhost:8086/actuator/health | Select-Object -ExpandProperty Content
Invoke-WebRequest http://localhost:8087/actuator/health | Select-Object -ExpandProperty Content
```

Expected result: each endpoint reports `"status":"UP"`.

## Smoke Test

Run the documented MVP scenario after the stack is healthy:

```powershell
mvn -pl tests/smoke -Prun-smoke test
```

The all-in-one helper can also be used:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/run-p1-smoke.ps1
```

It reuses a healthy local stack first and does not relaunch healthy services. If
only part of the stack is missing, it starts the missing apps one at a time and
waits for each health endpoint, which keeps the local JVM memory spike lower.
On constrained machines, the recommended path is:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-demo.ps1 -SkipBuild
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/run-p1-smoke.ps1
```

If runnable jars are missing or stale after code/configuration changes, run
`scripts/start-demo.ps1` once without `-SkipBuild`, then use the lightweight
reuse path above for subsequent smoke runs.

## Shutdown

Stop the Java processes and containers while preserving local infra volumes:

```powershell
.\scripts\stop-demo.ps1
```

Linux/macOS:

```bash
bash scripts/stop-demo.sh
```

Use `scripts/reset-local-infra.ps1` or `scripts/reset-local-infra.sh` when you
need a clean local PostgreSQL/MinIO volume reset.
