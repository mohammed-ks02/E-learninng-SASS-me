package com.school.finance.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.finance.domain.FeePlan;
import com.school.finance.domain.Invoice;
import com.school.finance.domain.Payment;
import com.school.finance.repository.FeePlanRepository;
import com.school.finance.repository.InvoiceRepository;
import com.school.finance.repository.PaymentRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptService {
  private static final Logger LOG = LoggerFactory.getLogger(ReceiptService.class);

  private final PaymentRepository paymentRepository;
  private final InvoiceRepository invoiceRepository;
  private final FeePlanRepository feePlanRepository;
  private final ReceiptPdfGenerator receiptPdfGenerator;
  private final ReceiptMediaClient receiptMediaClient;
  private final OutboxService outboxService;
  private final AuditClient auditClient;

  public ReceiptService(
      PaymentRepository paymentRepository,
      InvoiceRepository invoiceRepository,
      FeePlanRepository feePlanRepository,
      ReceiptPdfGenerator receiptPdfGenerator,
      ReceiptMediaClient receiptMediaClient,
      OutboxService outboxService,
      AuditClient auditClient
  ) {
    this.paymentRepository = paymentRepository;
    this.invoiceRepository = invoiceRepository;
    this.feePlanRepository = feePlanRepository;
    this.receiptPdfGenerator = receiptPdfGenerator;
    this.receiptMediaClient = receiptMediaClient;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
  }

  @Async
  public void generateReceiptAsync(
      String paymentId,
      String tenantId,
      String correlationId,
      String actorId,
      String actorRole,
      String bearerToken
  ) {
    try {
      generateReceipt(paymentId, tenantId, correlationId, actorId, actorRole, bearerToken);
    } catch (Exception ex) {
      LOG.error(
          "Failed to generate receipt payment={} tenant={} correlation={}",
          paymentId,
          tenantId,
          correlationId,
          ex
      );
    }
  }

  @Transactional
  public String generateReceipt(
      String paymentId,
      String tenantId,
      String correlationId,
      String actorId,
      String actorRole,
      String bearerToken
  ) {
    Payment payment = paymentRepository.findByTenantIdAndId(tenantId, paymentId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Payment not found"));
    if (payment.getReceiptMediaId() != null) {
      return payment.getReceiptMediaId();
    }

    Invoice invoice = invoiceRepository.findByTenantIdAndId(tenantId, payment.getInvoiceId())
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Invoice not found"));
    FeePlan feePlan = feePlanRepository.findByTenantIdAndId(tenantId, invoice.getFeePlanId())
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Fee plan not found"));

    Map<String, Object> before = paymentSnapshot(payment);
    byte[] pdfBytes = receiptPdfGenerator.generate(
        "Tenant " + tenantId,
        payment.getId(),
        invoice.getStudentId(),
        feePlan.getName(),
        invoice.getAmount(),
        payment.getAmount(),
        payment.getCurrency(),
        payment.getMethod(),
        payment.getReference(),
        payment.getPaidAt()
    );

    ReceiptMediaClient.UploadResult uploadResult = receiptMediaClient.uploadReceiptPdf(
        tenantId,
        actorId,
        "receipt-%s.pdf".formatted(payment.getId()),
        pdfBytes,
        correlationId,
        bearerToken
    );

    payment.attachReceipt(uploadResult.mediaId());
    paymentRepository.save(payment);

    Map<String, Object> after = paymentSnapshot(payment);
    outboxService.append(
        tenantId,
        "Payment",
        payment.getId(),
        "ReceiptGenerated",
        correlationId,
        actorId,
        actorRole,
        before,
        after
    );
    auditClient.record(new AuditEntry(
        tenantId,
        actorId,
        actorRole,
        "RECEIPT_GENERATED",
        "Payment",
        payment.getId(),
        before,
        after,
        correlationId,
        null
    ));
    return uploadResult.mediaId();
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
}
