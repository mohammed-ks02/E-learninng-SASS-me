# Sprint 1 Demo Scope

## In Scope

- Local infra for PostgreSQL, Keycloak, Redis, MinIO, and Kafka from `infra/docker-compose.yml`
- Spring Boot modules behind the gateway:
  - `gateway` on `8090`
  - `tenant-service` on `8081`
  - `finance-service` on `8082`
  - `people-service` on `8083`
  - `sis-service` on `8084`
  - `learning-service` on `8085`
  - `comm-service` on `8086`
  - `audit-service` on `8087`
- OAuth2 login and JWT-based RBAC through Keycloak
- Strict tenant-aware API access through the gateway
- The MVP happy path already represented by `tests/smoke`
  - tenant creation
  - tenant settings update
  - academic setup
  - people/profile setup
  - parent/student linking
  - admission submission and approval
  - teacher assignment
  - attendance session and alert generation
  - fee plan creation, invoice generation, and payment recording
  - audit trail and outbox verification

## Out of Scope

- Frontend applications
- Production deployment, secret management, and cloud infrastructure
- Background Kafka-driven audit demo path
- Full backup/restore, performance, or disaster recovery exercises
- Large-scale data seeding beyond the minimal demo scenario

## Demo Success Criteria

- Infra and all Spring Boot modules start on the documented local ports
- Gateway health and direct service health endpoints return `UP`
- A reviewer can execute the MVP scenario through the gateway
- One business action produces one audit entry in demo mode
- At least one tenant isolation check and one RBAC check are shown during the demo
- `mvn -pl tests/smoke -Prun-smoke test` completes successfully against the running stack
