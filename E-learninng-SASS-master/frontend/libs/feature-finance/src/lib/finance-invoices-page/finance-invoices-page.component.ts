import { Component, effect, inject, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
} from '@angular/forms';
import {
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { FinanceFacade } from '../finance.facade';
import {
  FinanceInvoiceRecord,
  FinanceInvoicesQuery,
} from '../finance.models';
import { InvoiceStatusBadgeComponent } from '../invoice-status-badge/invoice-status-badge.component';
import {
  DEFAULT_FINANCE_INVOICES_QUERY,
  compactId,
  formatDate,
  formatDateTime,
  formatMoney,
  normalizeFinanceQueryText,
} from '../finance.utils';

@Component({
  selector: 'lib-finance-invoices-page',
  imports: [
    InvoiceStatusBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    ReactiveFormsModule,
    SurfacePanelComponent,
  ],
  templateUrl: './finance-invoices-page.component.html',
  styleUrl: './finance-invoices-page.component.css',
})
export class FinanceInvoicesPageComponent {
  private readonly facade = inject(FinanceFacade);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly invoiceSelected = output<string>();
  readonly queryChanged = output<FinanceInvoicesQuery>();
  readonly vm = this.facade.vm;
  protected readonly compactId = compactId;
  protected readonly filterForm = this.formBuilder.group({
    studentId: this.formBuilder.control(''),
  });

  constructor() {
    effect(() => {
      this.filterForm.patchValue(
        {
          studentId: this.vm().invoicesQuery.studentId ?? '',
        },
        { emitEvent: false },
      );
    });
  }

  protected applyFilters(): void {
    this.queryChanged.emit({
      ...this.vm().invoicesQuery,
      studentId: normalizeFinanceQueryText(
        this.filterForm.controls.studentId.getRawValue(),
      ),
      page: 0,
    });
  }

  protected resetFilters(): void {
    this.filterForm.reset({
      studentId: '',
    });
    this.queryChanged.emit(DEFAULT_FINANCE_INVOICES_QUERY);
  }

  protected requestPage(page: number): void {
    this.queryChanged.emit({
      ...this.vm().invoicesQuery,
      page,
    });
  }

  protected openInvoice(invoiceId: string): void {
    this.invoiceSelected.emit(invoiceId);
  }

  protected noticeTitle(): string {
    switch (this.vm().invoicesState.status) {
      case 'loading':
        return this.vm().invoicesState.page?.content?.length
          ? 'Refreshing invoices'
          : 'Loading invoices';
      case 'idle':
        return 'Accounting access required';
      case 'empty':
        return 'No invoices found';
      case 'error':
        return 'Invoice queue unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().invoicesState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected issuedAtLabel(invoice: FinanceInvoiceRecord): string {
    return formatDateTime(invoice.issuedAt);
  }

  protected dueDateLabel(invoice: FinanceInvoiceRecord): string {
    return formatDate(invoice.dueDate);
  }

  protected amountLabel(invoice: FinanceInvoiceRecord): string {
    return formatMoney(invoice.amount, invoice.currency);
  }

  protected totalPaidLabel(invoice: FinanceInvoiceRecord): string {
    return formatMoney(invoice.totalPaid, invoice.currency);
  }

  protected outstandingLabel(invoice: FinanceInvoiceRecord): string {
    return formatMoney(invoice.outstandingAmount, invoice.currency);
  }
}
