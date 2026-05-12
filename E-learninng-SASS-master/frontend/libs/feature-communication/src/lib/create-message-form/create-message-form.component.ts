import { Component, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import { CreateCommunicationMessagePayload } from '../communication.models';
import { normalizeCommunicationText } from '../communication.utils';

@Component({
  selector: 'lib-create-message-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './create-message-form.component.html',
  styleUrl: './create-message-form.component.css',
})
export class CreateMessageFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateCommunicationMessagePayload>();

  protected readonly form = this.formBuilder.group({
    body: this.formBuilder.control('', [Validators.required]),
    mediaId: this.formBuilder.control('', [Validators.maxLength(26)]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      body: this.form.controls.body.getRawValue().trim(),
      mediaId: normalizeCommunicationText(this.form.controls.mediaId.getRawValue()),
    });
    this.form.reset({
      body: '',
      mediaId: '',
    });
  }

  protected controlInvalid(controlName: 'body' | 'mediaId'): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}
