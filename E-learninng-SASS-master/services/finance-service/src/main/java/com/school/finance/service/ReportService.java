package com.school.finance.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.finance.api.CollectionsReportResponse;
import com.school.finance.api.InvoiceResponse;
import com.school.finance.api.PageResponse;
import com.school.finance.domain.Invoice;
import com.school.finance.domain.Payment;
import com.school.finance.repository.InvoiceRepository;
import com.school.finance.repository.PaymentRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
  private static final List<String> UNPAID_STATUSES = List.of(
      Invoice.STATUS_ISSUED,
      Invoice.STATUS_PARTIALLY_PAID,
      Invoice.STATUS_OVERDUE
  );

  private final InvoiceRepository invoiceRepository;
  private final PaymentRepository paymentRepository;
  private final CurrentActorService currentActorService;

  public ReportService(
      InvoiceRepository invoiceRepository,
      PaymentRepository paymentRepository,
      CurrentActorService currentActorService
  ) {
    this.invoiceRepository = invoiceRepository;
    this.paymentRepository = paymentRepository;
    this.currentActorService = currentActorService;
  }

  @Transactional
  public PageResponse<InvoiceResponse> listUnpaidInvoices(int page, int size) {
    Page<Invoice> invoices = invoiceRepository.findAllByTenantIdAndStatusIn(
        currentActorService.tenantId(),
        UNPAID_STATUSES,
        pageRequest(page, size, Sort.by(Sort.Order.asc("dueDate"), Sort.Order.desc("createdAt")))
    );
    return PageResponse.from(invoices, invoice -> InvoiceResponse.from(invoice, totalPaid(invoice)));
  }

  @Transactional(readOnly = true)
  public CollectionsReportResponse collections(Instant from, Instant to, int page, int size) {
    if (from == null || to == null) {
      throw validationError("from", "from and to are required");
    }
    if (from.isAfter(to)) {
      throw validationError("from", "from must be before or equal to to");
    }

    Page<Payment> payments = paymentRepository.findAllByTenantIdAndPaidAtBetween(
        currentActorService.tenantId(),
        from,
        to,
        pageRequest(page, size, Sort.by(Sort.Order.desc("paidAt"), Sort.Order.desc("createdAt")))
    );
    return CollectionsReportResponse.from(payments, from, to, totalsByCurrency(from, to));
  }

  @Transactional(readOnly = true)
  public String exportUnpaidInvoicesCsv() {
    List<Invoice> invoices = invoiceRepository.findAllByTenantIdAndStatusInOrderByDueDateAscCreatedAtDesc(
        currentActorService.tenantId(),
        UNPAID_STATUSES
    );
    StringBuilder csv = new StringBuilder("tenant_id,invoice_id,student_id,amount,currency,status,due_date,issued_at\n");
    for (Invoice invoice : invoices) {
      csv.append(csv(invoice.getTenantId())).append(',')
          .append(csv(invoice.getId())).append(',')
          .append(csv(invoice.getStudentId())).append(',')
          .append(csv(invoice.getAmount())).append(',')
          .append(csv(invoice.getCurrency())).append(',')
          .append(csv(invoice.getStatus())).append(',')
          .append(csv(invoice.getDueDate())).append(',')
          .append(csv(invoice.getIssuedAt())).append('\n');
    }
    return csv.toString();
  }

  @Transactional(readOnly = true)
  public String exportCollectionsCsv(Instant from, Instant to) {
    if (from == null || to == null) {
      throw validationError("from", "from and to are required");
    }
    if (from.isAfter(to)) {
      throw validationError("from", "from must be before or equal to to");
    }

    List<PaymentRepository.PaymentExportRow> rows = paymentRepository.findExportRowsByTenantIdAndPaidAtBetween(
        currentActorService.tenantId(),
        from,
        to
    );
    StringBuilder csv = new StringBuilder("payment_id,invoice_id,student_id,amount,currency,method,paid_at,reference\n");
    for (PaymentRepository.PaymentExportRow row : rows) {
      csv.append(csv(row.getPaymentId())).append(',')
          .append(csv(row.getInvoiceId())).append(',')
          .append(csv(row.getStudentId())).append(',')
          .append(csv(row.getAmount())).append(',')
          .append(csv(row.getCurrency())).append(',')
          .append(csv(row.getMethod())).append(',')
          .append(csv(row.getPaidAt())).append(',')
          .append(csv(row.getReference())).append('\n');
    }
    return csv.toString();
  }

  private java.math.BigDecimal totalPaid(Invoice invoice) {
    java.math.BigDecimal total = paymentRepository.sumAmountByTenantIdAndInvoiceId(invoice.getTenantId(), invoice.getId());
    return total == null
        ? java.math.BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP)
        : total.setScale(2, java.math.RoundingMode.HALF_UP);
  }

  private java.util.Map<String, java.math.BigDecimal> totalsByCurrency(Instant from, Instant to) {
    java.util.Map<String, java.math.BigDecimal> totalsByCurrency = new java.util.LinkedHashMap<>();
    for (Object[] row : paymentRepository.sumAmountsByTenantIdAndPaidAtBetween(currentActorService.tenantId(), from, to)) {
      totalsByCurrency.put(
          String.valueOf(row[0]),
          ((java.math.BigDecimal) row[1]).setScale(2, java.math.RoundingMode.HALF_UP)
      );
    }
    return totalsByCurrency;
  }

  private String csv(Object value) {
    if (value == null) {
      return "";
    }
    String text = String.valueOf(value);
    if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
      return "\"" + text.replace("\"", "\"\"") + "\"";
    }
    return text;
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
}
