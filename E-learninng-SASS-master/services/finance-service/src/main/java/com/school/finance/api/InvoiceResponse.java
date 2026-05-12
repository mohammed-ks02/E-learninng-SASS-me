package com.school.finance.api;

import com.school.finance.domain.Invoice;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

public record InvoiceResponse(
    String id,
    String tenantId,
    String studentId,
    String parentId,
    String feePlanId,
    BigDecimal amount,
    String currency,
    String status,
    LocalDate dueDate,
    Instant issuedAt,
    BigDecimal totalPaid,
    BigDecimal outstandingAmount,
    Instant createdAt,
    Instant updatedAt
) {
  public static InvoiceResponse from(Invoice invoice, BigDecimal totalPaid) {
    BigDecimal normalizedPaid = normalize(totalPaid);
    BigDecimal outstanding = invoice.getAmount().subtract(normalizedPaid);
    if (outstanding.signum() < 0) {
      outstanding = BigDecimal.ZERO;
    }
    return new InvoiceResponse(
        invoice.getId(),
        invoice.getTenantId(),
        invoice.getStudentId(),
        invoice.getParentId(),
        invoice.getFeePlanId(),
        normalize(invoice.getAmount()),
        invoice.getCurrency(),
        invoice.getStatus(),
        invoice.getDueDate(),
        invoice.getIssuedAt(),
        normalizedPaid,
        normalize(outstanding),
        invoice.getCreatedAt(),
        invoice.getUpdatedAt()
    );
  }

  private static BigDecimal normalize(BigDecimal value) {
    return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        : value.setScale(2, RoundingMode.HALF_UP);
  }
}
