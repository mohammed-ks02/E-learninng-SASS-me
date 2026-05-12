import { Component, inject, output, input } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent, SurfacePanelComponent } from '@frontend/ui';
import { CreateTenantPayload } from '../tenant.models';

@Component({
  selector: 'lib-tenant-create-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule, SurfacePanelComponent],
  templateUrl: './tenant-create-form.component.html',
  styleUrl: './tenant-create-form.component.css',
})
export class TenantCreateFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<CreateTenantPayload>();

  protected readonly form = this.formBuilder.group({
    name: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(200),
    ]),
    slug: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(100),
      Validators.pattern(/^[a-z0-9-]+$/),
    ]),
    plan: this.formBuilder.control('', [Validators.maxLength(50)]),
    contactEmail: this.formBuilder.control('', [
      Validators.maxLength(200),
      Validators.email,
    ]),
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      name: normalizeRequiredValue(this.form.controls.name.getRawValue()),
      slug: normalizeRequiredValue(this.form.controls.slug.getRawValue()).toLowerCase(),
      plan: normalizeOptionalValue(this.form.controls.plan.getRawValue()),
      contactEmail: normalizeOptionalValue(
        this.form.controls.contactEmail.getRawValue(),
      ),
    });
  }

  protected useSuggestedSlug(): void {
    const suggestedSlug = toSlugCandidate(this.form.controls.name.getRawValue());

    this.form.controls.slug.setValue(suggestedSlug);
    this.form.controls.slug.markAsDirty();
  }

  protected controlInvalid(
    controlName: 'name' | 'slug' | 'plan' | 'contactEmail',
  ): boolean {
    const control = this.form.controls[controlName];

    return control.invalid && control.touched;
  }
}

function normalizeRequiredValue(value: string): string {
  return value.trim();
}

function normalizeOptionalValue(value: string): string | null {
  const normalized = value.trim();

  return normalized ? normalized : null;
}

function toSlugCandidate(value: string): string {
  return value
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 100);
}
