package com.school.audit.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

@Entity
@Table(name = "audit_log")
public class AuditLog {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "actor_id", nullable = false, length = 100)
  private String actorId;

  @Column(name = "actor_role", length = 20)
  private String actorRole;

  @Column(nullable = false, length = 100)
  private String action;

  @Column(name = "entity_type", nullable = false, length = 50)
  private String entityType;

  @Column(name = "entity_id", length = 26)
  private String entityId;

  @Column(name = "before_state")
  private String beforeState;

  @Column(name = "after_state")
  private String afterState;

  @Column(name = "correlation_id", nullable = false, length = 26)
  private String correlationId;

  @Column(name = "ip_address", length = 45)
  private String ipAddress;

  @Column(name = "occurred_at", nullable = false, updatable = false)
  private Instant occurredAt;

  @Column(name = "service_name", length = 50)
  private String serviceName;

  @Column(name = "dedupe_key", nullable = false, length = 64)
  private String dedupeKey;

  protected AuditLog() {
  }

  private AuditLog(
      String id,
      String tenantId,
      String actorId,
      String actorRole,
      String action,
      String entityType,
      String entityId,
      String beforeState,
      String afterState,
      String correlationId,
      String ipAddress,
      String serviceName,
      String dedupeKey,
      Instant occurredAt
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.actorId = requireText(actorId, "actorId", 100);
    this.actorRole = trimToNull(actorRole, 20);
    this.action = requireText(action, "action", 100);
    this.entityType = requireText(entityType, "entityType", 50);
    this.entityId = trimToNull(entityId, 26);
    this.beforeState = trimToNull(beforeState, Integer.MAX_VALUE);
    this.afterState = trimToNull(afterState, Integer.MAX_VALUE);
    this.correlationId = requireText(correlationId, "correlationId", 26);
    this.ipAddress = trimToNull(ipAddress, 45);
    this.serviceName = trimToNull(serviceName, 50);
    this.dedupeKey = requireText(dedupeKey, "dedupeKey", 64);
    this.occurredAt = occurredAt;
  }

  public static AuditLog create(
      String tenantId,
      String actorId,
      String actorRole,
      String action,
      String entityType,
      String entityId,
      String beforeState,
      String afterState,
      String correlationId,
      String ipAddress,
      String serviceName
  ) {
    String normalizedTenantId = requireText(tenantId, "tenantId", 26);
    String normalizedActorId = requireText(actorId, "actorId", 100);
    String normalizedActorRole = trimToNull(actorRole, 20);
    String normalizedAction = requireText(action, "action", 100);
    String normalizedEntityType = requireText(entityType, "entityType", 50);
    String normalizedEntityId = trimToNull(entityId, 26);
    String normalizedBeforeState = trimToNull(beforeState, Integer.MAX_VALUE);
    String normalizedAfterState = trimToNull(afterState, Integer.MAX_VALUE);
    String normalizedCorrelationId = requireText(correlationId, "correlationId", 26);
    String normalizedIpAddress = trimToNull(ipAddress, 45);
    String normalizedServiceName = trimToNull(serviceName, 50);
    return new AuditLog(
        IdGenerator.ulid(),
        normalizedTenantId,
        normalizedActorId,
        normalizedActorRole,
        normalizedAction,
        normalizedEntityType,
        normalizedEntityId,
        normalizedBeforeState,
        normalizedAfterState,
        normalizedCorrelationId,
        normalizedIpAddress,
        normalizedServiceName,
        dedupeKey(
            normalizedTenantId,
            normalizedActorId,
            normalizedActorRole,
            normalizedAction,
            normalizedEntityType,
            normalizedEntityId,
            normalizedBeforeState,
            normalizedAfterState,
            normalizedCorrelationId
        ),
        Instant.now()
    );
  }

  @PrePersist
  void onCreate() {
    if (occurredAt == null) {
      occurredAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getActorId() {
    return actorId;
  }

  public String getActorRole() {
    return actorRole;
  }

  public String getAction() {
    return action;
  }

  public String getEntityType() {
    return entityType;
  }

  public String getEntityId() {
    return entityId;
  }

  public String getBeforeState() {
    return beforeState;
  }

  public String getAfterState() {
    return afterState;
  }

  public String getCorrelationId() {
    return correlationId;
  }

  public String getIpAddress() {
    return ipAddress;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }

  public String getServiceName() {
    return serviceName;
  }

  public String getDedupeKey() {
    return dedupeKey;
  }

  public static String dedupeKey(
      String tenantId,
      String actorId,
      String actorRole,
      String action,
      String entityType,
      String entityId,
      String beforeState,
      String afterState,
      String correlationId
  ) {
    String payload = String.join(
        "\u001F",
        normalizedPart(tenantId),
        normalizedPart(actorId),
        normalizedPart(actorRole),
        normalizedPart(action),
        normalizedPart(entityType),
        normalizedPart(entityId),
        normalizedPart(beforeState),
        normalizedPart(afterState),
        normalizedPart(correlationId)
    );
    return sha256Hex(payload);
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

  private static String normalizedPart(String value) {
    String normalized = trimToNull(value, Integer.MAX_VALUE);
    return normalized == null ? "<null>" : normalized;
  }

  private static String sha256Hex(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 is not available", ex);
    }
  }
}
