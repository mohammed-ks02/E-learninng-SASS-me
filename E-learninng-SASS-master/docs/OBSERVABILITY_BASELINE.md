**Observability Baseline

Summary
- Add structured JSON logging and a minimal Prometheus metrics exposure across services.

What I changed
- Added `logback-spring.xml` in `libs/school-core/src/main/resources` which:
  - Emits human-readable console logs for `local` and `dev` profiles.
  - Emits structured JSON logs using `logstash-logback-encoder` in non-local profiles.
  - Promotes `correlationId` and `tenantId` from MDC to top-level JSON fields and adds `service` field.
- Added `logstash-logback-encoder` and `micrometer-registry-prometheus` to `libs/school-core/pom.xml`.
- Exposed `prometheus` actuator endpoint in all service `application.yaml` files and the `gateway` so Prometheus can scrape metrics.

Why this approach
- Reuses `logstash-logback-encoder` (already present in the parent POM) to produce compact JSON records parsable by ELK/Cloud logging.
- Promotes MDC keys: `correlationId` and `tenantId` which are set by existing request filters in `libs/school-web`/`gateway`.
- Keeps local developer logs human-readable by enabling a text console in `local,dev` Spring profiles.

Inspect logs locally
- Run a service in local profile (default) and it will print readable logs to console.
- To exercise JSON logs locally, start the service without `local`/`dev` profiles, e.g.:

```bash
# from service directory
mvn -Dspring-boot.run.profiles=prod spring-boot:run
```

- Example of a JSON log line produced in non-local profile (single-line):

```json
{"timestamp":"2026-04-18T12:34:56.789Z","level":"INFO","logger":"com.school.tenant.TenantController","thread":"http-nio-8081-exec-1","message":"Created tenant","correlationId":"01ARZ3NDEKTSV4RRFFQ69G5FAV","tenantId":"tenant-01","stacktrace":null,"service":"tenant-service"}
```

Remaining items for full production observability
- Centralized log routing (Fluentd/Vector/Filebeat) and retention/alerts.
- Structured audit events and correlation across async boundaries (outbox events should carry correlationId/tenantId as well).
- SLI/SLO-based dashboards and alerting rules.

*** End of doc
