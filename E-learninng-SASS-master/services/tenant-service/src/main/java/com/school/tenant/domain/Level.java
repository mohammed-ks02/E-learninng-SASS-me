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
@Table(name = "level")
public class Level {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
  private Tenant tenant;

  @Column(name = "academic_year_id", nullable = false, length = 26)
  private String academicYearId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "academic_year_id", insertable = false, updatable = false)
  private AcademicYear academicYear;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "order_index", nullable = false)
  private int orderIndex;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Level() {
  }

  private Level(String id, String tenantId, String academicYearId, String name, int orderIndex) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.academicYearId = requireText(academicYearId, "academicYearId", 26);
    this.name = requireText(name, "name", 100);
    this.orderIndex = orderIndex;
  }

  public static Level create(String tenantId, String academicYearId, String name, int orderIndex) {
    return new Level(IdGenerator.ulid(), tenantId, academicYearId, name, orderIndex);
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

  public String getAcademicYearId() {
    return academicYearId;
  }

  public String getName() {
    return name;
  }

  public int getOrderIndex() {
    return orderIndex;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String fieldName, int maxLength) {
    if (value == null) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    String trimmed = value.trim();
    if (trimmed.isEmpty()) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
