import { Component, effect, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { PanelStateNoticeComponent } from '@frontend/ui';
import {
  TenantStatus,
  TENANT_STATUSES,
  UpdateTenantStatusPayload,
} from '../tenant.models';
import { humanizeTenantStatus, normalizeTenantStatus } from '../tenant.utils';

@Component({
  selector: 'lib-tenant-status-update-form',
  imports: [PanelStateNoticeComponent, ReactiveFormsModule],
  templateUrl: './tenant-status-update-form.component.html',
  styleUrl: './tenant-status-update-form.component.css',
})
export class TenantStatusUpdateFormComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly currentStatus = input<TenantStatus | null>(null);
  readonly submitting = input(false);
  readonly errorMessage = input('');
  readonly submitted = output<UpdateTenantStatusPayload>();
  readonly cancelRequested = output<void>();

  protected readonly statuses = TENANT_STATUSES;
  protected readonly form = this.formBuilder.group({
    status: this.formBuilder.control<TenantStatus>('ACTIVE', {
      validators: [Validators.required],
    }),
  });
  constructor() {
    effect(() => {
      const normalizedStatus = normalizeTenantStatus(this.currentStatus()) ?? 'ACTIVE';

      this.form.controls.status.setValue(normalizedStatus, {
        emitEvent: false,
      });
    });
  }

  protected submit(): void {
    if (this.form.invalid || this.unchangedSelection()) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitted.emit({
      status: this.form.controls.status.getRawValue(),
    });
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }

  protected labelForStatus(status: TenantStatus): string {
    return humanizeTenantStatus(status);
  }

  protected unchangedSelection(): boolean {
    return this.form.controls.status.getRawValue() === this.currentStatus();
  }
}
