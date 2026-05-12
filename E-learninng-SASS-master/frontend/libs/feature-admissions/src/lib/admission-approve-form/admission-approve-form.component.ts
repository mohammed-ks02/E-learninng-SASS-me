import { Component, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { ApproveAdmissionPayload } from '../admissions.models';

@Component({
  selector: 'lib-admission-approve-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './admission-approve-form.component.html',
  styleUrl: './admission-approve-form.component.css',
})
export class AdmissionApproveFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<ApproveAdmissionPayload>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    keycloakUserId: this.formBuilder.control('', [Validators.maxLength(100)]),
    classGroupId: this.formBuilder.control('', [Validators.maxLength(26)]),
    medicalNotes: this.formBuilder.control('', [Validators.maxLength(2000)]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      keycloakUserId: normalizeOptionalValue(
        this.form.controls.keycloakUserId.getRawValue(),
      ),
      classGroupId: normalizeOptionalValue(
        this.form.controls.classGroupId.getRawValue(),
      ),
      medicalNotes: normalizeOptionalValue(
        this.form.controls.medicalNotes.getRawValue(),
      ),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(
    controlName: 'keycloakUserId' | 'classGroupId' | 'medicalNotes',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}

function normalizeOptionalValue(value: string): string | null {
  const normalized = value.trim();

  return normalized ? normalized : null;
}
