package com.school.tenant.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "class_group")
public class ClassGroup {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
  private Tenant tenant;

  @Column(name = "level_id", nullable = false, length = 26)
  private String levelId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "level_id", insertable = false, updatable = false)
  private Level level;

  @Column(nullable = false, length = 100)
  private String name;

  @Column
  private Integer capacity;

  @Column(length = 50)
  private String room;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected ClassGroup() {
  }

  private ClassGroup(String id, String tenantId, String levelId, String name, Integer capacity, String room) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.levelId = requireText(levelId, "levelId", 26);
    this.name = requireText(name, "name", 100);
    this.capacity = capacity;
    this.room = trimToNull(room, 50);
  }

  public static ClassGroup create(
      String tenantId,
      String levelId,
      String name,
      Integer capacity,
      String room
  ) {
    return new ClassGroup(IdGenerator.ulid(), tenantId, levelId, name, capacity, room);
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

  public String getLevelId() {
    return levelId;
  }

  public String getName() {
    return name;
  }

  public Integer getCapacity() {
    return capacity;
  }

  public String getRoom() {
    return room;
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
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
