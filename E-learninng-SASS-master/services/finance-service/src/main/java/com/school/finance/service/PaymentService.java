package com.school.finance.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.finance.api.PaymentResponse;
import com.school.finance.api.RecordPaymentRequest;
import com.school.finance.domain.Invoice;
import com.school.finance.domain.Payment;
import com.school.finance.repository.InvoiceRepository;
import com.school.finance.repository.PaymentRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {
  private static final Set<String> ALLOWED_CURRENCIES = Set.of("MAD", "EUR", "USD", "XOF", "XAF");

  private final InvoiceRepository invoiceRepository;
  private final PaymentRepository paymentRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;
  private final AuditClient auditClient;
  private final RequestAuditContext requestAuditContext;

  public PaymentService(
      InvoiceRepository invoiceRepository,
      PaymentRepository paymentRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService,
      AuditClient auditClient,
      RequestAuditContext requestAuditContext
  ) {
    this.invoiceRepository = invoiceRepository;
    this.paymentRepository = paymentRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
    this.requestAuditContext = requestAuditContext;
  }

  @Transactional
  public PaymentResponse recordPayment(String invoiceId, RecordPaymentRequest request) {
    String tenantId = currentActorService.tenantId();
    Invoice invoice = invoiceRepository.findByTenantIdAndId(tenantId, normalizeId(invoiceId, "invoiceId"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Invoice not found"));
    if (!invoice.canAcceptPayment()) {
      throw validationError("status", "Invoice cannot accept payments in status " + invoice.getStatus());
    }

    String requestCurrency = normalizeCurrency(request.currency());
    if (!invoice.getCurrency().equals(requestCurrency)) {
      throw validationError("currency", "Payment currency must match invoice currency");
    }

    BigDecimal previousTotal = totalPaid(tenantId, invoice.getId());
    Map<String, Object> before = invoiceSnapshot(invoice, previousTotal);

    Payment payment = paymentRepository.save(
        Payment.create(
            tenantId,
            invoice.getId(),
            request.amount(),
            requestCurrency,
            request.method(),
            request.reference(),
            request.paidAt(),
            currentActorService.subject()
        )
    );

    BigDecimal currentTotal = previousTotal.add(payment.getAmount()).setScale(2, RoundingMode.HALF_UP);
    invoice.applyPaymentTotal(currentTotal);
    invoiceRepository.save(invoice);

    Map<String, Object> after = invoiceSnapshot(invoice, currentTotal);
    Map<String, Object> outboxAfter = new LinkedHashMap<>();
    outboxAfter.put("invoice", after);
    outboxAfter.put("payment", paymentSnapshot(payment));

    outboxService.append(tenantId, "Invoice", invoice.getId(), "PaymentReceived", before, outboxAfter);
    auditClient.record(new AuditEntry(
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "PAYMENT_RECORDED",
        "Invoice",
        invoice.getId(),
        before,
        after,
        requestAuditContext.correlationId(),
        null
    ));

    return PaymentResponse.from(payment);
  }

  @Transactional(readOnly = true)
  public PageResult<PaymentResponse> listPayments(String invoiceId, int page, int size) {
    Invoice invoice = invoiceRepository.findByTenantIdAndId(currentActorService.tenantId(), normalizeId(invoiceId, "invoiceId"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Invoice not found"));
    return PageResult.from(
        paymentRepository.findAllByTenantIdAndInvoiceId(
            invoice.getTenantId(),
            invoice.getId(),
            pageRequest(page, size)
        ),
        PaymentResponse::from
    );
  }

  private BigDecimal totalPaid(String tenantId, String invoiceId) {
    BigDecimal total = paymentRepository.sumAmountByTenantIdAndInvoiceId(tenantId, invoiceId);
    return total == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : total.setScale(2, RoundingMode.HALF_UP);
  }

  private Map<String, Object> invoiceSnapshot(Invoice invoice, BigDecimal totalPaid) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", invoice.getId());
    snapshot.put("tenantId", invoice.getTenantId());
    snapshot.put("studentId", invoice.getStudentId());
    snapshot.put("parentId", invoice.getParentId());
    snapshot.put("feePlanId", invoice.getFeePlanId());
    snapshot.put("amount", invoice.getAmount());
    snapshot.put("currency", invoice.getCurrency());
    snapshot.put("status", invoice.getStatus());
    snapshot.put("dueDate", invoice.getDueDate());
    snapshot.put("issuedAt", invoice.getIssuedAt());
    snapshot.put("totalPaid", totalPaid);
    snapshot.put("createdAt", invoice.getCreatedAt());
    snapshot.put("updatedAt", invoice.getUpdatedAt());
    return snapshot;
  }

  private Map<String, Object> paymentSnapshot(Payment payment) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", payment.getId());
    snapshot.put("tenantId", payment.getTenantId());
    snapshot.put("invoiceId", payment.getInvoiceId());
    snapshot.put("amount", payment.getAmount());
    snapshot.put("currency", payment.getCurrency());
    snapshot.put("method", payment.getMethod());
    snapshot.put("reference", payment.getReference());
    snapshot.put("paidAt", payment.getPaidAt());
    snapshot.put("recordedBy", payment.getRecordedBy());
    snapshot.put("createdAt", payment.getCreatedAt());
    snapshot.put("receiptMediaId", payment.getReceiptMediaId());
    snapshot.put("receiptGeneratedAt", payment.getReceiptGeneratedAt());
    return snapshot;
  }

  private String normalizeId(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw validationError(field, field + " is required");
    }
    return value.trim();
  }

  private String normalizeCurrency(String value) {
    String normalized = normalizeId(value, "currency").toUpperCase(Locale.ROOT);
    if (!ALLOWED_CURRENCIES.contains(normalized)) {
      throw validationError("currency", "Unsupported currency");
    }
    return normalized;
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(
        ErrorCode.BAD_REQUEST,
        message,
        List.of(ValidationError.of(field, message))
    );
  }

  private PageRequest pageRequest(int page, int size) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0) {
      throw validationError("size", "size must be greater than 0");
    }
    if (size > 100) {
      throw validationError("size", "Max page size is 100");
    }
    return PageRequest.of(
        page,
        size,
        Sort.by(Sort.Direction.DESC, "paidAt").and(Sort.by(Sort.Direction.DESC, "createdAt"))
    );
  }
}
