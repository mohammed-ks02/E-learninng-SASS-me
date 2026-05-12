package com.school.finance.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

@Entity
@Table(name = "fee_plan")
public class FeePlan {
  private static final Set<String> ALLOWED_CURRENCIES = Set.of("MAD", "EUR", "USD", "XOF", "XAF");

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "academic_year_id", nullable = false, length = 26)
  private String academicYearId;

  @Column(nullable = false, length = 200)
  private String name;

  @Column
  private String description;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal amount;

  @Column(nullable = false, length = 3)
  private String currency;

  @Column(name = "applicable_to", length = 50)
  private String applicableTo;

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected FeePlan() {
  }

  private FeePlan(
      String id,
      String tenantId,
      String academicYearId,
      String name,
      String description,
      BigDecimal amount,
      String currency,
      String applicableTo,
      LocalDate dueDate
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.academicYearId = requireText(academicYearId, "academicYearId", 26);
    this.name = requireText(name, "name", 200);
    this.description = trimToNull(description, 4000);
    this.amount = requirePositiveAmount(amount);
    this.currency = normalizeCurrency(currency);
    this.applicableTo = trimToNull(applicableTo, 50);
    this.dueDate = dueDate;
  }

  public static FeePlan create(
      String tenantId,
      String academicYearId,
      String name,
      String description,
      BigDecimal amount,
      String currency,
      String applicableTo,
      LocalDate dueDate
  ) {
    return new FeePlan(
        IdGenerator.ulid(),
        tenantId,
        academicYearId,
        name,
        description,
        amount,
        currency,
        applicableTo,
        dueDate
    );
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

  public String getDescription() {
    return description;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getCurrency() {
    return currency;
  }

  public String getApplicableTo() {
    return applicableTo;
  }

  public LocalDate getDueDate() {
    return dueDate;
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

  private static BigDecimal requirePositiveAmount(BigDecimal value) {
    if (value == null || value.signum() <= 0) {
      throw new IllegalArgumentException("amount must be greater than zero");
    }
    return value.setScale(2, RoundingMode.HALF_UP);
  }

  private static String normalizeCurrency(String value) {
    String normalized = requireText(value, "currency", 3).toUpperCase(Locale.ROOT);
    if (!ALLOWED_CURRENCIES.contains(normalized)) {
      throw new IllegalArgumentException("Unsupported currency");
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
