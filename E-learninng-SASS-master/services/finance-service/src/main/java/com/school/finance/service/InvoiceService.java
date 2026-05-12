package com.school.finance.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.finance.api.InvoiceResponse;
import com.school.finance.api.PageResponse;
import com.school.finance.api.GenerateInvoiceRequest;
import com.school.finance.domain.FeePlan;
import com.school.finance.domain.Invoice;
import com.school.finance.repository.FeePlanRepository;
import com.school.finance.repository.InvoiceRepository;
import com.school.finance.repository.PaymentRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {
  private final InvoiceRepository invoiceRepository;
  private final FeePlanRepository feePlanRepository;
  private final PaymentRepository paymentRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;
  private final AuditClient auditClient;
  private final RequestAuditContext requestAuditContext;

  public InvoiceService(
      InvoiceRepository invoiceRepository,
      FeePlanRepository feePlanRepository,
      PaymentRepository paymentRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService,
      AuditClient auditClient,
      RequestAuditContext requestAuditContext
  ) {
    this.invoiceRepository = invoiceRepository;
    this.feePlanRepository = feePlanRepository;
    this.paymentRepository = paymentRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
    this.requestAuditContext = requestAuditContext;
  }

  @Transactional
  public InvoiceGenerationResult generateInvoice(GenerateInvoiceRequest request) {
    String tenantId = currentActorService.tenantId();
    String idempotencyKey = trimToNull(request.idempotencyKey());
    if (idempotencyKey != null) {
      Invoice existingInvoice = invoiceRepository.findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey).orElse(null);
      if (existingInvoice != null) {
        return new InvoiceGenerationResult(InvoiceResponse.from(existingInvoice, totalPaid(existingInvoice)), false);
      }
    }

    FeePlan feePlan = feePlanRepository.findByTenantIdAndId(tenantId, normalizeId(request.feePlanId(), "feePlanId"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Fee plan not found"));

    Invoice invoice = invoiceRepository.save(
        Invoice.issue(
            tenantId,
            normalizeId(request.studentId(), "studentId"),
            normalizeId(request.parentId(), "parentId"),
            feePlan,
            idempotencyKey
        )
    );

    Map<String, Object> after = snapshot(invoice, BigDecimal.ZERO);
    outboxService.append(tenantId, "Invoice", invoice.getId(), "InvoiceIssued", null, after);
    auditClient.record(new AuditEntry(
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "INVOICE_ISSUED",
        "Invoice",
        invoice.getId(),
        null,
        after,
        requestAuditContext.correlationId(),
        null
    ));

    return new InvoiceGenerationResult(InvoiceResponse.from(invoice, BigDecimal.ZERO), true);
  }

  @Transactional
  public PageResponse<InvoiceResponse> listInvoices(String studentId, int page, int size) {
    String tenantId = currentActorService.tenantId();

    PageRequest pageRequest = pageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    String normalizedStudentId = trimToNull(studentId);
    Page<Invoice> result;

    if (currentActorService.hasRole("PARENT")) {
      String parentId = currentActorService.subject();
      result = normalizedStudentId == null
          ? invoiceRepository.findAllByTenantIdAndParentId(tenantId, parentId, pageRequest)
          : invoiceRepository.findAllByTenantIdAndParentIdAndStudentId(
              tenantId,
              parentId,
              normalizedStudentId,
              pageRequest
          );
    } else {
      result = normalizedStudentId == null
          ? invoiceRepository.findAllByTenantId(tenantId, pageRequest)
          : invoiceRepository.findAllByTenantIdAndStudentId(tenantId, normalizedStudentId, pageRequest);
    }

    return PageResponse.from(result, invoice -> InvoiceResponse.from(invoice, totalPaid(invoice)));
  }

  @Transactional
  public InvoiceResponse getInvoice(String id) {
    Invoice invoice = requireReadableInvoice(id);
    return InvoiceResponse.from(invoice, totalPaid(invoice));
  }

  @Transactional
  public Invoice requireReadableInvoice(String id) {
    Invoice invoice = requireInvoice(id);
    if (currentActorService.hasRole("PARENT") && !invoice.getParentId().equals(currentActorService.subject())) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Parent can only access own invoices");
    }
    return invoice;
  }

  @Transactional
  public Invoice requireInvoice(String id) {
    return invoiceRepository.findByTenantIdAndId(currentActorService.tenantId(), normalizeId(id, "id"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Invoice not found"));
  }

  BigDecimal totalPaid(Invoice invoice) {
    BigDecimal total = paymentRepository.sumAmountByTenantIdAndInvoiceId(invoice.getTenantId(), invoice.getId());
    return total == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : total.setScale(2, RoundingMode.HALF_UP);
  }

  Map<String, Object> snapshot(Invoice invoice, BigDecimal totalPaid) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", invoice.getId());
    snapshot.put("tenantId", invoice.getTenantId());
    snapshot.put("studentId", invoice.getStudentId());
    snapshot.put("parentId", invoice.getParentId());
    snapshot.put("feePlanId", invoice.getFeePlanId());
    snapshot.put("idempotencyKey", invoice.getIdempotencyKey());
    snapshot.put("amount", invoice.getAmount());
    snapshot.put("currency", invoice.getCurrency());
    snapshot.put("status", invoice.getStatus());
    snapshot.put("dueDate", invoice.getDueDate());
    snapshot.put("issuedAt", invoice.getIssuedAt());
    snapshot.put("totalPaid", totalPaid == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : totalPaid);
    snapshot.put("createdAt", invoice.getCreatedAt());
    snapshot.put("updatedAt", invoice.getUpdatedAt());
    return snapshot;
  }

  private String normalizeId(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw validationError(field, field + " is required");
    }
    return value.trim();
  }

  private String trimToNull(String value) {
    if (value == null || value.trim().isEmpty()) {
      return null;
    }
    return value.trim();
  }

  private PageRequest pageRequest(int page, int size, Sort sort) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0 || size > 100) {
      throw validationError("size", "size must be between 1 and 100");
    }
    return PageRequest.of(page, size, sort);
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(
        ErrorCode.BAD_REQUEST,
        message,
        List.of(ValidationError.of(field, message))
    );
  }

  public record InvoiceGenerationResult(InvoiceResponse response, boolean created) {
  }
}
