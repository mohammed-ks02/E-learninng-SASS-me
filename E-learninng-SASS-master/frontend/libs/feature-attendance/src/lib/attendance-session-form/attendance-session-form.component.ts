import { Component, inject, input, output } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateAttendanceSessionPayload } from '../attendance.models';

@Component({
  selector: 'lib-attendance-session-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './attendance-session-form.component.html',
  styleUrl: './attendance-session-form.component.css',
})
export class AttendanceSessionFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateAttendanceSessionPayload>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group(
    {
      classGroupId: this.formBuilder.control('', [
        Validators.required,
        Validators.maxLength(26),
      ]),
      subjectId: this.formBuilder.control('', [Validators.maxLength(26)]),
      sessionDate: this.formBuilder.control('', [Validators.required]),
      startTime: this.formBuilder.control(''),
      endTime: this.formBuilder.control(''),
    },
    {
      validators: attendanceTimeRangeValidator,
    },
  );

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      classGroupId: this.form.controls.classGroupId.getRawValue().trim(),
      subjectId: normalizeOptionalValue(this.form.controls.subjectId.getRawValue()),
      sessionDate: this.form.controls.sessionDate.getRawValue(),
      startTime: normalizeOptionalValue(this.form.controls.startTime.getRawValue()),
      endTime: normalizeOptionalValue(this.form.controls.endTime.getRawValue()),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(
    controlName:
      | 'classGroupId'
      | 'subjectId'
      | 'sessionDate'
      | 'startTime'
      | 'endTime',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}

function attendanceTimeRangeValidator(
  control: AbstractControl,
): ValidationErrors | null {
  const startTime = control.get('startTime')?.value;
  const endTime = control.get('endTime')?.value;

  if (!startTime || !endTime) {
    return null;
  }

  return startTime <= endTime ? null : { invalidTimeRange: true };
}

function normalizeOptionalValue(value: string): string | null {
  const normalized = value.trim();

  return normalized ? normalized : null;
}
