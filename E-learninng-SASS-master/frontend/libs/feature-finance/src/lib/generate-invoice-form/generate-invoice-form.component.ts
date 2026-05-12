import { Component, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { GenerateFinanceInvoicePayload } from '../finance.models';
import { normalizeFinanceQueryText } from '../finance.utils';

@Component({
  selector: 'lib-generate-invoice-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './generate-invoice-form.component.html',
  styleUrl: './generate-invoice-form.component.css',
})
export class GenerateInvoiceFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<GenerateFinanceInvoicePayload>();

  protected readonly form = this.formBuilder.group({
    studentId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    feePlanId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    parentId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    idempotencyKey: this.formBuilder.control('', [Validators.maxLength(100)]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      studentId: this.form.controls.studentId.getRawValue().trim(),
      feePlanId: this.form.controls.feePlanId.getRawValue().trim(),
      parentId: this.form.controls.parentId.getRawValue().trim(),
      idempotencyKey: normalizeFinanceQueryText(
        this.form.controls.idempotencyKey.getRawValue(),
      ),
    });
  }

  protected reset(): void {
    this.form.reset({
      studentId: '',
      feePlanId: '',
      parentId: '',
      idempotencyKey: '',
    });
  }

  protected controlInvalid(
    controlName: 'studentId' | 'feePlanId' | 'parentId' | 'idempotencyKey',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}
