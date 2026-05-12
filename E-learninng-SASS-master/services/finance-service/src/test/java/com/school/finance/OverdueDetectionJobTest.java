package com.school.finance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.school.finance.domain.Invoice;
import com.school.finance.repository.InvoiceRepository;
import com.school.finance.service.OutboxService;
import com.school.finance.service.OverdueDetectionJob;
import com.school.web.AuditClient;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OverdueDetectionJobTest {

  @Mock
  private InvoiceRepository invoiceRepository;

  @Mock
  private OutboxService outboxService;

  @Mock
  private AuditClient auditClient;

  @Test
  void detectOverdueQueriesInvoicesWithinEachTenantScope() {
    OverdueDetectionJob job = new OverdueDetectionJob(invoiceRepository, outboxService, auditClient);
    Invoice overdueInvoice = mock(Invoice.class);

    when(invoiceRepository.findTenantIdsWithOverdueInvoices(any(LocalDate.class)))
        .thenReturn(List.of("tenant-alpha", "tenant-beta"));
    when(invoiceRepository.findAllByTenantIdAndStatusInAndDueDateBefore(eq("tenant-alpha"), eq(List.of("ISSUED")), any(LocalDate.class)))
        .thenReturn(List.of(overdueInvoice));
    when(invoiceRepository.findAllByTenantIdAndStatusInAndDueDateBefore(eq("tenant-beta"), eq(List.of("ISSUED")), any(LocalDate.class)))
        .thenReturn(List.of());
    when(overdueInvoice.getStatus()).thenReturn("ISSUED", "OVERDUE");
    when(overdueInvoice.promoteOverdueIfNecessary(any(LocalDate.class))).thenReturn(true);
    when(overdueInvoice.getTenantId()).thenReturn("tenant-alpha");
    when(overdueInvoice.getId()).thenReturn("invoice-1");

    job.detectOverdue();

    ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
    verify(invoiceRepository).findTenantIdsWithOverdueInvoices(dateCaptor.capture());
    LocalDate today = dateCaptor.getValue();
    verify(invoiceRepository).findAllByTenantIdAndStatusInAndDueDateBefore("tenant-alpha", List.of("ISSUED"), today);
    verify(invoiceRepository).findAllByTenantIdAndStatusInAndDueDateBefore("tenant-beta", List.of("ISSUED"), today);
    verify(invoiceRepository).save(overdueInvoice);
    verify(outboxService).append(
        eq("tenant-alpha"),
        eq("Invoice"),
        eq("invoice-1"),
        eq("PaymentOverdue"),
        any(),
        eq("system-overdue-job"),
        eq("SYSTEM"),
        any(),
        any()
    );
    verify(auditClient).record(any());
  }

  @Test
  void detectOverdueDoesNothingWhenNoTenantHasOverdueInvoices() {
    OverdueDetectionJob job = new OverdueDetectionJob(invoiceRepository, outboxService, auditClient);
    when(invoiceRepository.findTenantIdsWithOverdueInvoices(any(LocalDate.class))).thenReturn(List.of());

    job.detectOverdue();

    verify(invoiceRepository).findTenantIdsWithOverdueInvoices(any(LocalDate.class));
    verifyNoInteractions(outboxService, auditClient);
  }
}
