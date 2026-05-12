package com.school.tenant.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "tenant_settings")
public class TenantSettings {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
  private Tenant tenant;

  @Column(name = "key", nullable = false, length = 100)
  private String settingKey;

  @Column(name = "value")
  private String value;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected TenantSettings() {
  }

  private TenantSettings(String id, String tenantId, String settingKey, String value) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.settingKey = requireText(settingKey, "settingKey", 100);
    this.value = trimToNull(value);
  }

  public static TenantSettings create(String tenantId, String settingKey, String value) {
    return new TenantSettings(IdGenerator.ulid(), tenantId, settingKey, value);
  }

  public void updateValue(String value) {
    this.value = trimToNull(value);
    this.updatedAt = Instant.now();
  }

  @PrePersist
  void onCreate() {
    if (updatedAt == null) {
      updatedAt = Instant.now();
    }
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getSettingKey() {
    return settingKey;
  }

  public String getValue() {
    return value;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  private static String requireText(String value, String fieldName, int maxLength) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    if (normalized.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return normalized;
  }

  private static String trimToNull(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
