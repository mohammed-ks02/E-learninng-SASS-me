import { Component, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateAcademicSubjectRequest } from '@frontend/shared-models';

@Component({
  selector: 'lib-subject-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './subject-form.component.html',
  styleUrl: './subject-form.component.css',
})
export class SubjectFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateAcademicSubjectRequest>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    name: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(200),
    ]),
    code: this.formBuilder.control('', [Validators.maxLength(20)]),
    coefficient: this.formBuilder.control('1', [
      Validators.required,
      Validators.pattern(/^\d+(\.\d{1,2})?$/),
    ]),
  });

  protected submit(): void {
    if (this.form.invalid || Number(this.form.controls.coefficient.getRawValue()) <= 0) {
      this.form.markAllAsTouched();
      return;
    }

    const code = this.form.controls.code.getRawValue().trim();

    this.submitted.emit({
      name: this.form.controls.name.getRawValue().trim(),
      code: code ? code : null,
      coefficient: Number(this.form.controls.coefficient.getRawValue()),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(controlName: 'name' | 'code' | 'coefficient'): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }

  protected coefficientInvalid(): boolean {
    const coefficientControl = this.form.controls.coefficient;

    return (
      (coefficientControl.invalid || Number(coefficientControl.getRawValue()) <= 0) &&
      coefficientControl.touched
    );
  }
}
