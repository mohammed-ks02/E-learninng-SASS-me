package com.school.finance.service;

import com.school.core.util.IdGenerator;
import com.school.finance.domain.Invoice;
import com.school.finance.repository.InvoiceRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OverdueDetectionJob {
  private static final String JOB_ACTOR_ID = "system-overdue-job";
  private static final String JOB_ACTOR_ROLE = "SYSTEM";
  private static final List<String> OVERDUE_CANDIDATE_STATUSES = List.of(Invoice.STATUS_ISSUED);

  private final InvoiceRepository invoiceRepository;
  private final OutboxService outboxService;
  private final AuditClient auditClient;

  public OverdueDetectionJob(
      InvoiceRepository invoiceRepository,
      OutboxService outboxService,
      AuditClient auditClient
  ) {
    this.invoiceRepository = invoiceRepository;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
  }

  @Scheduled(cron = "${school.finance.overdue.cron:0 0 8 * * *}")
  @Transactional
  public void detectOverdue() {
    LocalDate today = LocalDate.now();
    for (String tenantId : invoiceRepository.findTenantIdsWithOverdueInvoices(today)) {
      List<Invoice> overdueInvoices = invoiceRepository.findAllByTenantIdAndStatusInAndDueDateBefore(
          tenantId,
          OVERDUE_CANDIDATE_STATUSES,
          today
      );
      for (Invoice invoice : overdueInvoices) {
        Map<String, Object> before = Map.of("status", invoice.getStatus());
        if (!invoice.promoteOverdueIfNecessary(today)) {
          continue;
        }
        invoiceRepository.save(invoice);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("status", invoice.getStatus());
        String correlationId = IdGenerator.ulid();
        outboxService.append(
            invoice.getTenantId(),
            "Invoice",
            invoice.getId(),
            "PaymentOverdue",
            correlationId,
            JOB_ACTOR_ID,
            JOB_ACTOR_ROLE,
            before,
            after
        );
        auditClient.record(new AuditEntry(
            invoice.getTenantId(),
            JOB_ACTOR_ID,
            JOB_ACTOR_ROLE,
            "PAYMENT_OVERDUE",
            "Invoice",
            invoice.getId(),
            before,
            after,
            correlationId,
            null
        ));
      }
    }
  }
}
