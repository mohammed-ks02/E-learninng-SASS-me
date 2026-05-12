# Security Secrets

Tracked files must not contain runnable passwords, client secrets, admin passwords, API tokens, or internal-service secrets. Production secrets must come from the deployment secret manager or CI/CD secret store. Local demo secrets are generated into gitignored files only.

## Required Secrets

| Variable | Required by | Notes |
| --- | --- | --- |
| `POSTGRES_PASSWORD` or `DB_PASS` | `tenant-service`, `people-service`, `sis-service`, `learning-service`, `finance-service`, `comm-service`, `audit-service` | Database password for the configured service database user. |
| `INTERNAL_SERVICE_CLIENT_ID` | gateway and all backend services | Confidential Keycloak client used for service-to-service calls. The local generator uses `gateway`. |
| `INTERNAL_SERVICE_CLIENT_SECRET` | gateway and all backend services | Confidential client secret. No default is allowed in production. |
| `MINIO_SECRET_KEY` or `MINIO_ROOT_PASSWORD` | `comm-service`, backup/restore scripts | Object storage secret key. |
| `MINIO_ACCESS_KEY` or `MINIO_ROOT_USER` | `comm-service`, backup/restore scripts | Object storage access key. Treat as sensitive in production. |
| `KEYCLOAK_ADMIN_PASSWORD` | local compose bootstrap only | Required only when starting the local Keycloak container. Do not use the local admin in production. |
| `DEMO_USER_PASSWORD` | local Keycloak realm rendering and smoke tests | Local/demo only. Never use for production users. |

## Required Runtime Values

These are not secrets, but production should set them explicitly instead of relying on localhost-oriented development defaults.

| Variable | Required by | Notes |
| --- | --- | --- |
| `KEYCLOAK_ISSUER_URI` | gateway and all backend services | JWT issuer and default source for the internal service token URI. |
| `INTERNAL_SERVICE_TOKEN_URI` | gateway and all backend services | Optional when the token endpoint can be derived from `KEYCLOAK_ISSUER_URI`; set explicitly for nonstandard IdP paths. |
| `DB_URL` | each backend service | Use a per-service JDBC URL in production. |
| `DB_USER` or `POSTGRES_USER` | each backend service | Use a least-privileged database user per environment. |
| `TENANT_SERVICE_URI` | gateway, `sis-service` | Tenant API routing and tenant status checks. |
| `PEOPLE_SERVICE_URI` | gateway, `comm-service`, `learning-service` | People API routing and internal lookups. |
| `SIS_SERVICE_URI` | gateway | SIS API routing. |
| `LEARNING_SERVICE_URI` | gateway | Learning API routing. |
| `FINANCE_SERVICE_URI` | gateway | Finance API routing. |
| `COMM_SERVICE_URI` | gateway, `finance-service`, `learning-service`, `sis-service` | Communication API routing and receipt/media operations. |
| `AUDIT_SERVICE_URI` | gateway, `learning-service` | Audit API routing and synchronous audit writes. |
| `KAFKA_BOOTSTRAP_SERVERS` | event-producing services and `audit-service` | Required when `SCHOOL_KAFKA_ENABLED=true`. |
| `MINIO_ENDPOINT`, `MINIO_BUCKET`, `MINIO_REGION` | `comm-service`, backup/restore scripts | Object storage target. |

## Local Development

Generate local-only credentials instead of editing tracked defaults:

```powershell
powershell -ExecutionPolicy Bypass -File infra/scripts/generate-dev-env.ps1
```

Linux/macOS:

```bash
bash infra/scripts/generate-dev-env.sh
```

The generator writes:

- `infra/.env`
- `infra/.runtime/keycloak/realm-school-saas.json`

Both paths are gitignored. The generated values are for local development and smoke tests only.

## Keycloak Realm Template

`infra/keycloak/realm-school-saas.json` is a template. It intentionally contains `${INTERNAL_SERVICE_CLIENT_SECRET}` and `${DEMO_USER_PASSWORD}` placeholders instead of real credentials. Do not import the tracked template directly into a production Keycloak realm. Render a local file with the generator, or provision production clients and users through the environment's identity-management process.

## Startup Failure Policy

Backend services and the gateway reference required secret placeholders directly. If `POSTGRES_PASSWORD`, `INTERNAL_SERVICE_CLIENT_ID`, `INTERNAL_SERVICE_CLIENT_SECRET`, or required MinIO credentials are absent, startup fails with a Spring placeholder/configuration error. The gateway also fails fast when internal service auth is incomplete.
