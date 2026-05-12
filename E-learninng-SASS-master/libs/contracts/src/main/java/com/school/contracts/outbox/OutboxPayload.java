package com.school.contracts.outbox;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.school.core.util.IdGenerator;
import java.time.Instant;
import java.util.Objects;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OutboxPayload(
    String eventId,
    String eventType,
    String schemaVersion,
    String tenantId,
    String actorId,
    String actorRole,
    String correlationId,
    String aggregateType,
    String aggregateId,
    Object before,
    Object after,
    Instant occurredAt
) {
  public OutboxPayload {
    eventId = requireText(eventId, "eventId");
    eventType = requireText(eventType, "eventType");
    schemaVersion = requireText(schemaVersion, "schemaVersion");
    tenantId = requireText(tenantId, "tenantId");
    actorId = requireText(actorId, "actorId");
    correlationId = requireText(correlationId, "correlationId");
    aggregateType = requireText(aggregateType, "aggregateType");
    aggregateId = requireText(aggregateId, "aggregateId");
    occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
  }

  public static OutboxPayload of(
      String eventType,
      String tenantId,
      String actorId,
      String actorRole,
      String correlationId,
      String aggregateType,
      String aggregateId,
      Object before,
      Object after
  ) {
    return new OutboxPayload(
        IdGenerator.ulid(),
        eventType,
        "1.0",
        tenantId,
        actorId,
        actorRole,
        correlationId,
        aggregateType,
        aggregateId,
        before,
        after,
        Instant.now()
    );
  }

  private static String requireText(String value, String fieldName) {
    Objects.requireNonNull(value, fieldName);
    String trimmed = value.trim();
    if (trimmed.isEmpty()) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    return trimmed;
  }
}
