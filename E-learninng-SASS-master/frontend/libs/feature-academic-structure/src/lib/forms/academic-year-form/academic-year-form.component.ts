import { Component, inject, input, output } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateAcademicYearRequest } from '@frontend/shared-models';

@Component({
  selector: 'lib-academic-year-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './academic-year-form.component.html',
  styleUrl: './academic-year-form.component.css',
})
export class AcademicYearFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateAcademicYearRequest>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group(
    {
      name: this.formBuilder.control('', [
        Validators.required,
        Validators.maxLength(100),
      ]),
      startDate: this.formBuilder.control('', [Validators.required]),
      endDate: this.formBuilder.control('', [Validators.required]),
      active: this.formBuilder.control(true),
    },
    {
      validators: academicYearDateRangeValidator,
    },
  );

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      name: this.form.controls.name.getRawValue().trim(),
      startDate: this.form.controls.startDate.getRawValue(),
      endDate: this.form.controls.endDate.getRawValue(),
      active: this.form.controls.active.getRawValue(),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(controlName: 'name' | 'startDate' | 'endDate'): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}

function academicYearDateRangeValidator(
  control: AbstractControl,
): ValidationErrors | null {
  const startDate = control.get('startDate')?.value;
  const endDate = control.get('endDate')?.value;

  if (!startDate || !endDate) {
    return null;
  }

  return startDate <= endDate ? null : { invalidDateRange: true };
}
