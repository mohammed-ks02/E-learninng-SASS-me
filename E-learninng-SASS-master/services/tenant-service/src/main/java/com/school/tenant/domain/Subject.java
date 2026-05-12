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
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "subject")
public class Subject {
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

  @Column(nullable = false, length = 200)
  private String name;

  @Column(length = 20)
  private String code;

  @Column(nullable = false, precision = 4, scale = 2)
  private BigDecimal coefficient;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Subject() {
  }

  private Subject(
      String id,
      String tenantId,
      String academicYearId,
      String name,
      String code,
      BigDecimal coefficient
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.academicYearId = requireText(academicYearId, "academicYearId", 26);
    this.name = requireText(name, "name", 200);
    this.code = trimToNull(code, 20);
    this.coefficient = coefficient;
  }

  public static Subject create(
      String tenantId,
      String academicYearId,
      String name,
      String code,
      BigDecimal coefficient
  ) {
    return new Subject(IdGenerator.ulid(), tenantId, academicYearId, name, code, coefficient);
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

  public String getCode() {
    return code;
  }

  public BigDecimal getCoefficient() {
    return coefficient;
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
