# Production Configuration

Production deployments must provide secrets from the deployment secret manager or the CI/CD environment. The repository no longer ships runnable secret values in tracked defaults.

See `SECURITY_SECRETS.md` for the complete per-service secret and runtime variable matrix.

## Required Secrets

Set these before starting any backend service or the gateway:

| Variable | Used by | Purpose |
| --- | --- | --- |
| `POSTGRES_PASSWORD` or `DB_PASS` | backend services | PostgreSQL password for the service database user |
| `INTERNAL_SERVICE_CLIENT_ID` | gateway and services | Keycloak confidential client used for service-to-service calls |
| `INTERNAL_SERVICE_CLIENT_SECRET` | gateway and services | Secret for the internal service client |
| `KEYCLOAK_ADMIN_PASSWORD` | local compose only | Keycloak bootstrap admin password |
| `MINIO_ROOT_PASSWORD` or `MINIO_SECRET_KEY` | comm-service, backup scripts | MinIO/S3 secret key |

Set these non-secret runtime values explicitly in production:

| Variable | Purpose |
| --- | --- |
| `KEYCLOAK_ISSUER_URI` | JWT issuer for resource servers |
| `DB_URL` or `POSTGRES_PORT` plus per-service database name | JDBC connection target |
| `KAFKA_BOOTSTRAP_SERVERS` | Kafka brokers when `SCHOOL_KAFKA_ENABLED=true` |
| `TENANT_SERVICE_URI`, `PEOPLE_SERVICE_URI`, `SIS_SERVICE_URI`, `LEARNING_SERVICE_URI`, `FINANCE_SERVICE_URI`, `COMM_SERVICE_URI`, `AUDIT_SERVICE_URI` | gateway and internal client routing |
| `MINIO_ENDPOINT`, `MINIO_BUCKET`, `MINIO_ACCESS_KEY` | comm-service object storage |
| `MEDIA_ALLOWED_CONTENT_TYPES`, `MEDIA_MAX_FILE_SIZE_BYTES` | comm-service media allowlist and max object size |

## Local Development

Use generated local credentials instead of editing tracked defaults:

```bash
bash infra/scripts/generate-dev-env.sh
```

Windows:

```powershell
powershell -ExecutionPolicy Bypass -File infra/scripts/generate-dev-env.ps1
```

The generator writes `infra/.env` and `infra/.runtime/keycloak/realm-school-saas.json`. Both paths are gitignored.

## Logging

All backend services and the gateway emit JSON logs unless `SPRING_PROFILES_ACTIVE=local` is set. Local profile keeps readable console logs for developer runs only.

## Media

Comm-service rejects uploads outside the configured media allowlist or size limit. See `MEDIA_SECURITY_POLICY.md` for the default allowed types, authorization rules, and storage requirements.
