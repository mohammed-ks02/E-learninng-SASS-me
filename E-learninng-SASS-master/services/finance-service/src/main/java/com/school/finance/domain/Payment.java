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
import java.util.Locale;
import java.util.Set;

@Entity
@Table(name = "payment")
public class Payment {
  private static final Set<String> ALLOWED_CURRENCIES = Set.of("MAD", "EUR", "USD", "XOF", "XAF");
  private static final Set<String> ALLOWED_METHODS = Set.of("CASH", "BANK_TRANSFER", "CHECK", "ONLINE");

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "invoice_id", nullable = false, length = 26)
  private String invoiceId;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal amount;

  @Column(nullable = false, length = 3)
  private String currency;

  @Column(nullable = false, length = 20)
  private String method;

  @Column(length = 100)
  private String reference;

  @Column(name = "paid_at", nullable = false)
  private Instant paidAt;

  @Column(name = "recorded_by", nullable = false, length = 26)
  private String recordedBy;

  @Column(name = "receipt_media_id", length = 26)
  private String receiptMediaId;

  @Column(name = "receipt_generated_at")
  private Instant receiptGeneratedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Payment() {
  }

  private Payment(
      String id,
      String tenantId,
      String invoiceId,
      BigDecimal amount,
      String currency,
      String method,
      String reference,
      Instant paidAt,
      String recordedBy
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.invoiceId = requireText(invoiceId, "invoiceId", 26);
    this.amount = requirePositiveAmount(amount);
    this.currency = normalizeCurrency(currency);
    this.method = normalizeMethod(method);
    this.reference = trimToNull(reference, 100);
    if (paidAt == null) {
      throw new IllegalArgumentException("paidAt is required");
    }
    this.paidAt = paidAt;
    this.recordedBy = requireText(recordedBy, "recordedBy", 26);
  }

  public static Payment create(
      String tenantId,
      String invoiceId,
      BigDecimal amount,
      String currency,
      String method,
      String reference,
      Instant paidAt,
      String recordedBy
  ) {
    return new Payment(
        IdGenerator.ulid(),
        tenantId,
        invoiceId,
        amount,
        currency,
        method,
        reference,
        paidAt,
        recordedBy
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

  public String getInvoiceId() {
    return invoiceId;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getCurrency() {
    return currency;
  }

  public String getMethod() {
    return method;
  }

  public String getReference() {
    return reference;
  }

  public Instant getPaidAt() {
    return paidAt;
  }

  public String getRecordedBy() {
    return recordedBy;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public String getReceiptMediaId() {
    return receiptMediaId;
  }

  public Instant getReceiptGeneratedAt() {
    return receiptGeneratedAt;
  }

  public void attachReceipt(String mediaId) {
    this.receiptMediaId = requireText(mediaId, "receiptMediaId", 26);
    this.receiptGeneratedAt = Instant.now();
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

  private static String normalizeMethod(String value) {
    String normalized = requireText(value, "method", 20).toUpperCase(Locale.ROOT);
    if (!ALLOWED_METHODS.contains(normalized)) {
      throw new IllegalArgumentException("Unsupported payment method");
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
