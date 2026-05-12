package com.school.comm.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notification")
public class Notification {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "recipient_id", nullable = false, length = 100)
  private String recipientId;

  @Column(nullable = false, length = 50)
  private String type;

  @Column(nullable = false, length = 500)
  private String title;

  @Column
  private String body;

  @Column(name = "entity_type", length = 50)
  private String entityType;

  @Column(name = "entity_id", length = 26)
  private String entityId;

  @Column(name = "read_at")
  private Instant readAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Notification() {
  }

  private Notification(
      String id,
      String tenantId,
      String recipientId,
      String type,
      String title,
      String body,
      String entityType,
      String entityId
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.recipientId = requireText(recipientId, "recipientId", 100);
    this.type = requireText(type, "type", 50);
    this.title = requireText(title, "title", 500);
    this.body = trimToNull(body, Integer.MAX_VALUE);
    this.entityType = trimToNull(entityType, 50);
    this.entityId = trimToNull(entityId, 26);
  }

  public static Notification create(
      String tenantId,
      String recipientId,
      String type,
      String title,
      String body,
      String entityType,
      String entityId
  ) {
    return new Notification(IdGenerator.ulid(), tenantId, recipientId, type, title, body, entityType, entityId);
  }

  public void markRead() {
    if (readAt == null) {
      readAt = Instant.now();
    }
  }

  @PrePersist
  void onCreate() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getRecipientId() {
    return recipientId;
  }

  public String getType() {
    return type;
  }

  public String getTitle() {
    return title;
  }

  public String getBody() {
    return body;
  }

  public String getEntityType() {
    return entityType;
  }

  public String getEntityId() {
    return entityId;
  }

  public Instant getReadAt() {
    return readAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String fieldName, int maxLength) {
    String normalized = trimToNull(value, maxLength);
    if (normalized == null) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    return normalized;
  }

  private static String trimToNull(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (maxLength != Integer.MAX_VALUE && trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
