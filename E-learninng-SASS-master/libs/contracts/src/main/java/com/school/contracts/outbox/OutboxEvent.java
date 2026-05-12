package com.school.contracts.outbox;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "outbox_event")
public class OutboxEvent {
  public static final String STATUS_PENDING = "PENDING";
  public static final String STATUS_PUBLISHED = "PUBLISHED";
  public static final String STATUS_FAILED = "FAILED";

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private String tenantId;

  @Column(name = "aggregate_type", nullable = false, updatable = false)
  private String aggregateType;

  @Column(name = "aggregate_id", nullable = false, updatable = false, length = 26)
  private String aggregateId;

  @Column(name = "event_type", nullable = false, updatable = false)
  private String eventType;

  @Column(nullable = false, updatable = false, columnDefinition = "TEXT")
  private String payload;

  @Column(nullable = false)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "published_at")
  private Instant publishedAt;

  protected OutboxEvent() {}

  private OutboxEvent(
      String id,
      String tenantId,
      String aggregateType,
      String aggregateId,
      String eventType,
      String payload,
      String status,
      Instant createdAt,
      Instant publishedAt
  ) {
    this.id = requireText(id, "id");
    this.tenantId = requireText(tenantId, "tenantId");
    this.aggregateType = requireText(aggregateType, "aggregateType");
    this.aggregateId = requireText(aggregateId, "aggregateId");
    this.eventType = requireText(eventType, "eventType");
    this.payload = requireText(payload, "payload");
    this.status = requireText(status, "status");
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    this.publishedAt = publishedAt;
  }

  public static OutboxEvent of(
      String aggregateType,
      String aggregateId,
      String eventType,
      String payload,
      String tenantId
  ) {
    return new OutboxEvent(
        IdGenerator.ulid(),
        tenantId,
        aggregateType,
        aggregateId,
        eventType,
        payload,
        STATUS_PENDING,
        Instant.now(),
        null
    );
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getAggregateType() {
    return aggregateType;
  }

  public String getAggregateId() {
    return aggregateId;
  }

  public String getEventType() {
    return eventType;
  }

  public String getPayload() {
    return payload;
  }

  public String getStatus() {
    return status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public void markPublished(Instant publishedAt) {
    this.status = STATUS_PUBLISHED;
    this.publishedAt = publishedAt == null ? Instant.now() : publishedAt;
  }

  public void markFailed() {
    this.status = STATUS_FAILED;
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
