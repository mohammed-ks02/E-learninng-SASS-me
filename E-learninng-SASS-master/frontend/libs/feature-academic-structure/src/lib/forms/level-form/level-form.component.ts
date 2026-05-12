import { Component, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateAcademicLevelRequest } from '@frontend/shared-models';

@Component({
  selector: 'lib-level-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './level-form.component.html',
  styleUrl: './level-form.component.css',
})
export class LevelFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateAcademicLevelRequest>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    name: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(100),
    ]),
    orderIndex: this.formBuilder.control('0', [
      Validators.required,
      Validators.pattern(/^\d+$/),
    ]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      name: this.form.controls.name.getRawValue().trim(),
      orderIndex: Number(this.form.controls.orderIndex.getRawValue()),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(controlName: 'name' | 'orderIndex'): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}
