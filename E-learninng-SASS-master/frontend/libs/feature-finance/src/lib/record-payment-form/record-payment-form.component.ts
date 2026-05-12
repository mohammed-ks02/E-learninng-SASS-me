import { Component, effect, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import {
  FINANCE_CURRENCIES,
  FINANCE_PAYMENT_METHODS,
  FinanceCurrencyCode,
  FinanceInvoiceRecord,
  FinancePaymentMethod,
  RecordFinancePaymentPayload,
} from '../finance.models';
import {
  formatDateTimeLocalValue,
  formatMoney,
  parseDateTimeLocal,
  toMoneyNumber,
} from '../finance.utils';

@Component({
  selector: 'lib-record-payment-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './record-payment-form.component.html',
  styleUrl: './record-payment-form.component.css',
})
export class RecordPaymentFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);
  private hydratedInvoiceId: string | null = null;

  readonly invoice = input<FinanceInvoiceRecord | null>(null);
  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<RecordFinancePaymentPayload>();
  readonly cancelRequested = output<void>();

  protected readonly currencies = FINANCE_CURRENCIES;
  protected readonly methods = FINANCE_PAYMENT_METHODS;
  protected readonly form = this.formBuilder.group({
    amount: this.formBuilder.control(0, [
      Validators.required,
      Validators.min(0.01),
    ]),
    currency: this.formBuilder.control<FinanceCurrencyCode>('MAD'),
    method: this.formBuilder.control<FinancePaymentMethod>('CASH'),
    reference: this.formBuilder.control('', [Validators.maxLength(100)]),
    paidAt: this.formBuilder.control(formatDateTimeLocalValue(), [
      Validators.required,
    ]),
  });

  constructor() {
    effect(() => {
      const invoice = this.invoice();

      if (!invoice || invoice.id === this.hydratedInvoiceId) {
        return;
      }

      const outstandingAmount = Number(
        Math.max(toMoneyNumber(invoice.outstandingAmount), 0.01).toFixed(2),
      );

      this.form.reset({
        amount: outstandingAmount,
        currency: invoice.currency,
        method: 'CASH',
        reference: '',
        paidAt: formatDateTimeLocalValue(),
      });
      this.hydratedInvoiceId = invoice.id;
    });
  }

  protected submit(): void {
    if (!this.invoice()) {
      return;
    }

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const paidAt = parseDateTimeLocal(this.form.controls.paidAt.getRawValue());

    if (!paidAt) {
      this.form.controls.paidAt.markAsTouched();
      this.form.controls.paidAt.setErrors({ invalidDateTime: true });
      return;
    }

    this.submitted.emit({
      amount: Number(this.form.controls.amount.getRawValue()),
      currency: this.form.controls.currency.getRawValue(),
      method: this.form.controls.method.getRawValue(),
      reference: normalizeReference(this.form.controls.reference.getRawValue()),
      paidAt,
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(
    controlName: 'amount' | 'currency' | 'method' | 'reference' | 'paidAt',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }

  protected amountPreview(): string {
    const invoice = this.invoice();

    return invoice
      ? formatMoney(this.form.controls.amount.getRawValue(), invoice.currency)
      : '--';
  }
}

function normalizeReference(value: string): string | null {
  const trimmed = value.trim();

  return trimmed ? trimmed : null;
}
