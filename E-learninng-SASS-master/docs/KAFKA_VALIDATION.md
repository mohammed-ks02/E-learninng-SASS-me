**Kafka Validation**

This document describes how to run the Kafka-enabled outbox validation locally and in CI.

Local (quick) — embedded Kafka + Testcontainers Postgres

- Prereqs: Docker running (Testcontainers uses Docker).
- Run the new integration test (audit service):

  mvn -B -ntp -pl services/audit-service -DskipSmokeTests=true -Dtest=OutboxRoundTripIntegrationTest test

- What it verifies:
  - An `OutboxEvent` row is created in DB
  - `OutboxPublisher` publishes the event to Kafka
  - `AuditEventConsumer` receives and processes the event (verified via mocked `AuditLogService`)
  - The outbox row status becomes `PUBLISHED` and repeated publishes do not cause duplicates

Existing embedded-Kafka canonical test

- You can also run the existing test that demonstrates the same flow:

  mvn -B -ntp -pl services/audit-service -DskipSmokeTests=true -Dtest=OutboxKafkaFlowIntegrationTest test

Full-stack (docker-compose) validation

- To validate against the full infra (Kafka in docker-compose):
  - Edit `infra/.env` and set `SCHOOL_KAFKA_ENABLED=true` (or export the env var locally).
  - Start infra: `docker compose --env-file infra/.env -f infra/docker-compose.yml up -d`
  - Build services and run the smoke scenarios or start jars to exercise flows.

CI notes

- CI runs the kafka-enabled outbox tests in the `verify` job. The tests configure `school.kafka.enabled=true` themselves and use Embedded Kafka + Testcontainers, so no extra infra is required on the CI runners.

Recommendations

- Keep module-level embedded-Kafka tests for CI (fast and isolated).
- Use compose-based full-stack validation only for occasional e2e smoke runs (longer and more fragile).
- If you want CI to run the full-stack Kafka smoke, add a conditional job that sets `SCHOOL_KAFKA_ENABLED=true` and brings up `infra/docker-compose.yml` before starting services.