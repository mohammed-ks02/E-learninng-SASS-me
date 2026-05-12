package com.school.comm.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "notification_preference",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_notification_preference",
        columnNames = {"tenant_id", "user_id", "event_type"}
    )
)
public class NotificationPreference {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "user_id", nullable = false, length = 100)
  private String userId;

  @Column(name = "event_type", nullable = false, length = 100)
  private String eventType;

  @Column(name = "in_app", nullable = false)
  private boolean inApp;

  @Column(nullable = false)
  private boolean email;

  @Column(nullable = false)
  private boolean sms;

  protected NotificationPreference() {
  }

  private NotificationPreference(
      String id,
      String tenantId,
      String userId,
      String eventType,
      boolean inApp,
      boolean email,
      boolean sms
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.userId = requireText(userId, "userId", 100);
    this.eventType = requireText(eventType, "eventType", 100);
    this.inApp = inApp;
    this.email = email;
    this.sms = sms;
  }

  public static NotificationPreference create(
      String tenantId,
      String userId,
      String eventType,
      boolean inApp,
      boolean email,
      boolean sms
  ) {
    return new NotificationPreference(IdGenerator.ulid(), tenantId, userId, eventType, inApp, email, sms);
  }

  public void update(boolean inApp, boolean email, boolean sms) {
    this.inApp = inApp;
    this.email = email;
    this.sms = sms;
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getUserId() {
    return userId;
  }

  public String getEventType() {
    return eventType;
  }

  public boolean isInApp() {
    return inApp;
  }

  public boolean isEmail() {
    return email;
  }

  public boolean isSms() {
    return sms;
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
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
