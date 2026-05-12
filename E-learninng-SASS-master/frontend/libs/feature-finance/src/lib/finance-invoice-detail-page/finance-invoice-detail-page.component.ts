import { Component, computed, inject, output, signal } from '@angular/core';
import {
  DrawerPanelComponent,
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { FinanceFacade } from '../finance.facade';
import {
  FinancePaymentRecord,
  RecordFinancePaymentPayload,
} from '../finance.models';
import { InvoiceStatusBadgeComponent } from '../invoice-status-badge/invoice-status-badge.component';
import { RecordPaymentFormComponent } from '../record-payment-form/record-payment-form.component';
import {
  compactId,
  formatDate,
  formatDateTime,
  formatMoney,
  humanizeEnum,
  paymentReceiptLabel,
  paymentReceiptTone,
} from '../finance.utils';

@Component({
  selector: 'lib-finance-invoice-detail-page',
  imports: [
    DrawerPanelComponent,
    InvoiceStatusBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    RecordPaymentFormComponent,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './finance-invoice-detail-page.component.html',
  styleUrl: './finance-invoice-detail-page.component.css',
})
export class FinanceInvoiceDetailPageComponent {
  private readonly facade = inject(FinanceFacade);

  readonly backRequested = output<void>();
  readonly vm = this.facade.vm;
  protected readonly paymentDrawerOpen = signal(false);
  protected readonly compactId = compactId;
  protected readonly selectedInvoice = computed(() => this.vm().selectedInvoice);

  protected back(): void {
    this.backRequested.emit();
  }

  protected openPaymentDrawer(): void {
    if (!this.vm().canRecordPayments) {
      return;
    }

    this.facade.resetActionState('recordPayment');
    this.paymentDrawerOpen.set(true);
  }

  protected closePaymentDrawer(): void {
    this.facade.resetActionState('recordPayment');
    this.paymentDrawerOpen.set(false);
  }

  protected requestPaymentsPage(page: number): void {
    this.facade.setPaymentsPage(page);
  }

  protected async recordPayment(
    payload: RecordFinancePaymentPayload,
  ): Promise<void> {
    const payment = await this.facade.recordPayment(payload);

    if (payment) {
      this.closePaymentDrawer();
    }
  }

  protected invoiceNoticeTitle(): string {
    switch (this.vm().invoiceState.status) {
      case 'loading':
        return this.selectedInvoice() ? 'Refreshing invoice' : 'Loading invoice';
      case 'idle':
        return 'Invoice selection required';
      case 'error':
        return 'Invoice detail unavailable';
      default:
        return '';
    }
  }

  protected invoiceNoticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().invoiceState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected paymentsNoticeTitle(): string {
    switch (this.vm().paymentsState.status) {
      case 'loading':
        return this.vm().paymentsState.page?.content?.length
          ? 'Refreshing payments'
          : 'Loading payments';
      case 'idle':
        return 'Invoice selection required';
      case 'empty':
        return 'No payments recorded';
      case 'error':
        return 'Payments unavailable';
      default:
        return '';
    }
  }

  protected paymentsNoticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().paymentsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected amountLabel(value: number | string, currency: string): string {
    return formatMoney(value, currency);
  }

  protected issuedAtLabel(value: string | null | undefined): string {
    return formatDateTime(value);
  }

  protected dueDateLabel(value: string | null | undefined): string {
    return formatDate(value);
  }

  protected paymentMethodLabel(payment: FinancePaymentRecord): string {
    return humanizeEnum(payment.method);
  }

  protected paymentReceiptLabel(payment: FinancePaymentRecord): string {
    return paymentReceiptLabel(payment);
  }

  protected paymentReceiptTone(payment: FinancePaymentRecord): 'success' | 'accent' {
    return paymentReceiptTone(payment);
  }
}
