package com.school.contracts.event;

import com.school.core.util.IdGenerator;
import java.time.Instant;
import java.util.Objects;

public abstract class BaseDomainEvent {
  private static final String DEFAULT_SCHEMA_VERSION = "1.0";

  private final String eventId;
  private final String eventType;
  private final String schemaVersion;
  private final String tenantId;
  private final String actorId;
  private final String correlationId;
  private final Instant occurredAt;

  protected BaseDomainEvent(
      String eventType,
      String tenantId,
      String actorId,
      String correlationId
  ) {
    this(eventType, DEFAULT_SCHEMA_VERSION, tenantId, actorId, correlationId);
  }

  protected BaseDomainEvent(
      String eventType,
      String schemaVersion,
      String tenantId,
      String actorId,
      String correlationId
  ) {
    this.eventId = IdGenerator.ulid();
    this.eventType = requireText(eventType, "eventType");
    this.schemaVersion = requireText(schemaVersion, "schemaVersion");
    this.tenantId = requireText(tenantId, "tenantId");
    this.actorId = requireText(actorId, "actorId");
    this.correlationId = requireText(correlationId, "correlationId");
    this.occurredAt = Instant.now();
  }

  public String getEventId() {
    return eventId;
  }

  public String getEventType() {
    return eventType;
  }

  public String getSchemaVersion() {
    return schemaVersion;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getActorId() {
    return actorId;
  }

  public String getCorrelationId() {
    return correlationId;
  }

  public Instant getOccurredAt() {
    return occurredAt;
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
