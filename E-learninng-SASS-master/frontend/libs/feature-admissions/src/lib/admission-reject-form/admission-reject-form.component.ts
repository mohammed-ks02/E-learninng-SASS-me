import { Component, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { RejectAdmissionPayload } from '../admissions.models';

@Component({
  selector: 'lib-admission-reject-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './admission-reject-form.component.html',
  styleUrl: './admission-reject-form.component.css',
})
export class AdmissionRejectFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<RejectAdmissionPayload>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    reason: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(1000),
    ]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      reason: this.form.controls.reason.getRawValue().trim(),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected reasonInvalid(): boolean {
    const control = this.form.controls.reason;

    return control.invalid && control.touched;
  }
}
