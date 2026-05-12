import { Component, inject, input, output } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateLearningAssessmentPayload } from '../learning.models';

@Component({
  selector: 'lib-learning-assessment-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './learning-assessment-form.component.html',
  styleUrl: './learning-assessment-form.component.css',
})
export class LearningAssessmentFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateLearningAssessmentPayload>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    classGroupId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    academicYearId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    subjectId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    title: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(200),
    ]),
    assessmentDate: this.formBuilder.control('', [Validators.required]),
    maxScore: this.formBuilder.control('20.00', [
      Validators.required,
      decimalMinValidator(0.01),
    ]),
    coefficient: this.formBuilder.control('1.00', [
      Validators.required,
      decimalMinValidator(0.01),
    ]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      classGroupId: this.form.controls.classGroupId.getRawValue().trim(),
      academicYearId: this.form.controls.academicYearId.getRawValue().trim(),
      subjectId: this.form.controls.subjectId.getRawValue().trim(),
      title: this.form.controls.title.getRawValue().trim(),
      assessmentDate: this.form.controls.assessmentDate.getRawValue(),
      maxScore: Number.parseFloat(this.form.controls.maxScore.getRawValue()),
      coefficient: Number.parseFloat(
        this.form.controls.coefficient.getRawValue(),
      ),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(
    controlName:
      | 'classGroupId'
      | 'academicYearId'
      | 'subjectId'
      | 'title'
      | 'assessmentDate'
      | 'maxScore'
      | 'coefficient',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}

function decimalMinValidator(min: number) {
  return (control: AbstractControl): ValidationErrors | null => {
    const value = control.value;
    const parsedValue = Number.parseFloat(
      typeof value === 'string' ? value : `${value ?? ''}`,
    );

    if (!Number.isFinite(parsedValue)) {
      return { decimalValue: true };
    }

    return parsedValue >= min ? null : { decimalMin: true };
  };
}
