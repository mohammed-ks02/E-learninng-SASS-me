import { Component, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateCommunicationConversationPayload } from '../communication.models';
import { normalizeCommunicationText } from '../communication.utils';

@Component({
  selector: 'lib-create-conversation-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './create-conversation-form.component.html',
  styleUrl: './create-conversation-form.component.css',
})
export class CreateConversationFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateCommunicationConversationPayload>();
  readonly cancelRequested = output<void>();

  protected readonly form = this.formBuilder.group({
    teacherId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(100),
    ]),
    parentId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(100),
    ]),
    studentId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(26),
    ]),
    subject: this.formBuilder.control('', [Validators.maxLength(500)]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      teacherId: this.form.controls.teacherId.getRawValue().trim(),
      parentId: this.form.controls.parentId.getRawValue().trim(),
      studentId: this.form.controls.studentId.getRawValue().trim(),
      subject: normalizeCommunicationText(this.form.controls.subject.getRawValue()),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected controlInvalid(
    controlName: 'teacherId' | 'parentId' | 'studentId' | 'subject',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}
