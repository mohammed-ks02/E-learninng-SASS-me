import { Component, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateClassGroupRequest } from '@frontend/shared-models';

@Component({
  selector: 'lib-class-group-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './class-group-form.component.html',
  styleUrl: './class-group-form.component.css',
})
export class ClassGroupFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateClassGroupRequest>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    name: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(100),
    ]),
    capacity: this.formBuilder.control('', [
      Validators.required,
      Validators.pattern(/^[1-9]\d*$/),
    ]),
    room: this.formBuilder.control('', [Validators.maxLength(50)]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const room = this.form.controls.room.getRawValue().trim();

    this.submitted.emit({
      name: this.form.controls.name.getRawValue().trim(),
      capacity: Number(this.form.controls.capacity.getRawValue()),
      room: room ? room : null,
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(controlName: 'name' | 'capacity' | 'room'): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}
