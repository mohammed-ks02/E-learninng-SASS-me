import { Component, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { GenerateLearningReportCardPayload } from '../learning.models';

@Component({
  selector: 'lib-learning-report-card-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './learning-report-card-form.component.html',
  styleUrl: './learning-report-card-form.component.css',
})
export class LearningReportCardFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<GenerateLearningReportCardPayload>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    studentId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    academicYearId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    termId: this.formBuilder.control('', [Validators.maxLength(26)]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      studentId: this.form.controls.studentId.getRawValue().trim(),
      academicYearId: this.form.controls.academicYearId.getRawValue().trim(),
      termId: normalizeOptionalValue(this.form.controls.termId.getRawValue()),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(
    controlName: 'studentId' | 'academicYearId' | 'termId',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}

function normalizeOptionalValue(value: string): string | null {
  const normalized = value.trim();

  return normalized ? normalized : null;
}
