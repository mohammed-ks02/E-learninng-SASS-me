package com.school.finance.api;

import com.school.finance.domain.Payment;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

public record PaymentResponse(
    String id,
    String tenantId,
    String invoiceId,
    BigDecimal amount,
    String currency,
    String method,
    String reference,
    Instant paidAt,
    String recordedBy,
    Instant createdAt,
    String receiptMediaId,
    Instant receiptGeneratedAt
) {
  public static PaymentResponse from(Payment payment) {
    return new PaymentResponse(
        payment.getId(),
        payment.getTenantId(),
        payment.getInvoiceId(),
        payment.getAmount().setScale(2, RoundingMode.HALF_UP),
        payment.getCurrency(),
        payment.getMethod(),
        payment.getReference(),
        payment.getPaidAt(),
        payment.getRecordedBy(),
        payment.getCreatedAt(),
        payment.getReceiptMediaId(),
        payment.getReceiptGeneratedAt()
    );
  }
}
