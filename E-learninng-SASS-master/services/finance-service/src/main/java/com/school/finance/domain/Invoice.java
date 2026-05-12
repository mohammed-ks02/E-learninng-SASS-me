package com.school.finance.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

@Entity
@Table(name = "invoice")
public class Invoice {
  public static final String STATUS_ISSUED = "ISSUED";
  public static final String STATUS_PARTIALLY_PAID = "PARTIALLY_PAID";
  public static final String STATUS_PAID = "PAID";
  public static final String STATUS_OVERDUE = "OVERDUE";
  public static final String STATUS_CANCELLED = "CANCELLED";

  private static final Set<String> ALLOWED_CURRENCIES = Set.of("MAD", "EUR", "USD", "XOF", "XAF");

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "student_id", nullable = false, length = 26)
  private String studentId;

  @Column(name = "parent_id", nullable = false, length = 26)
  private String parentId;

  @Column(name = "fee_plan_id", nullable = false, length = 26)
  private String feePlanId;

  @Column(name = "idempotency_key", length = 100)
  private String idempotencyKey;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal amount;

  @Column(nullable = false, length = 3)
  private String currency;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "issued_at")
  private Instant issuedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected Invoice() {
  }

  private Invoice(
      String id,
      String tenantId,
      String studentId,
      String parentId,
      String feePlanId,
      String idempotencyKey,
      BigDecimal amount,
      String currency,
      String status,
      LocalDate dueDate,
      Instant issuedAt
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.studentId = requireText(studentId, "studentId", 26);
    this.parentId = requireText(parentId, "parentId", 26);
    this.feePlanId = requireText(feePlanId, "feePlanId", 26);
    this.idempotencyKey = trimToNull(idempotencyKey, 100);
    this.amount = requirePositiveAmount(amount);
    this.currency = normalizeCurrency(currency);
    this.status = requireText(status, "status", 20);
    this.dueDate = dueDate;
    this.issuedAt = issuedAt;
  }

  public static Invoice issue(
      String tenantId,
      String studentId,
      String parentId,
      FeePlan feePlan,
      String idempotencyKey
  ) {
    return new Invoice(
        IdGenerator.ulid(),
        tenantId,
        studentId,
        parentId,
        feePlan.getId(),
        idempotencyKey,
        feePlan.getAmount(),
        feePlan.getCurrency(),
        STATUS_ISSUED,
        feePlan.getDueDate(),
        Instant.now()
    );
  }

  public boolean promoteOverdueIfNecessary(LocalDate today) {
    if (dueDate == null || !dueDate.isBefore(today)) {
      return false;
    }
    if (!STATUS_ISSUED.equals(status)) {
      return false;
    }
    status = STATUS_OVERDUE;
    updatedAt = Instant.now();
    return true;
  }

  public boolean canAcceptPayment() {
    return STATUS_ISSUED.equals(status) || STATUS_PARTIALLY_PAID.equals(status) || STATUS_OVERDUE.equals(status);
  }

  public void applyPaymentTotal(BigDecimal totalPaid) {
    BigDecimal normalizedTotal = requireNonNegativeAmount(totalPaid);
    status = normalizedTotal.compareTo(amount) >= 0 ? STATUS_PAID : STATUS_PARTIALLY_PAID;
    updatedAt = Instant.now();
  }

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) {
      createdAt = now;
    }
    if (updatedAt == null) {
      updatedAt = now;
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

  public String getStudentId() {
    return studentId;
  }

  public String getParentId() {
    return parentId;
  }

  public String getFeePlanId() {
    return feePlanId;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getCurrency() {
    return currency;
  }

  public String getStatus() {
    return status;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public Instant getIssuedAt() {
    return issuedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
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

  private static BigDecimal requireNonNegativeAmount(BigDecimal value) {
    if (value == null || value.signum() < 0) {
      throw new IllegalArgumentException("amount must not be negative");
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
