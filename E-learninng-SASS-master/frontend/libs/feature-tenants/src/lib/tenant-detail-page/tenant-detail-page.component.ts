import { DatePipe } from '@angular/common';
import { computed, Component, effect, inject, input, output, signal } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import {
  DrawerPanelComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import {
  TenantActionState,
  TenantRecentRecord,
  TenantRecord,
  TenantResourceState,
  UpdateTenantStatusPayload,
} from '../tenant.models';
import {
  compactId,
  describeTouchSource,
  humanizeTenantStatus,
  tenantStatusTone,
} from '../tenant.utils';
import { TenantStatusUpdateFormComponent } from '../tenant-status-update-form/tenant-status-update-form.component';

@Component({
  selector: 'lib-tenant-detail-page',
  imports: [
    DatePipe,
    DrawerPanelComponent,
    PanelStateNoticeComponent,
    ReactiveFormsModule,
    StatusBadgeComponent,
    SurfacePanelComponent,
    TenantStatusUpdateFormComponent,
  ],
  templateUrl: './tenant-detail-page.component.html',
  styleUrl: './tenant-detail-page.component.css',
})
export class TenantDetailPageComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly selectedTenantId = input<string | null>(null);
  readonly detailState = input.required<TenantResourceState<TenantRecord>>();
  readonly statusState = input.required<TenantActionState>();
  readonly recentTenants = input<readonly TenantRecentRecord[]>([]);
  readonly actionNotice = input('');

  readonly tenantRequested = output<string>();
  readonly refreshRequested = output<void>();
  readonly statusSubmitted = output<UpdateTenantStatusPayload>();
  readonly auditRequested = output<string>();

  protected readonly statusDrawerOpen = signal(false);
  protected readonly lookupForm = this.formBuilder.group({
    tenantId: this.formBuilder.control('', [
      Validators.required,
      Validators.maxLength(100),
    ]),
  });
  protected readonly currentTenant = computed(() => this.detailState().data);

  constructor() {
    effect(() => {
      const selectedTenantId = this.selectedTenantId() ?? '';

      if (selectedTenantId !== this.lookupForm.controls.tenantId.getRawValue()) {
        this.lookupForm.controls.tenantId.setValue(selectedTenantId, {
          emitEvent: false,
        });
      }
    });
  }

  protected loadTenant(): void {
    if (this.lookupForm.invalid) {
      this.lookupForm.markAllAsTouched();
      return;
    }

    this.tenantRequested.emit(this.lookupForm.controls.tenantId.getRawValue().trim());
  }

  protected refresh(): void {
    this.refreshRequested.emit();
  }

  protected openStatusDrawer(): void {
    if (!this.currentTenant()) {
      return;
    }

    this.statusDrawerOpen.set(true);
  }

  protected closeStatusDrawer(): void {
    this.statusDrawerOpen.set(false);
  }

  protected submitStatus(payload: UpdateTenantStatusPayload): void {
    this.statusSubmitted.emit(payload);
  }

  protected requestAudit(tenantId: string): void {
    this.auditRequested.emit(tenantId);
  }

  protected openRecentTenant(tenantId: string): void {
    this.lookupForm.controls.tenantId.setValue(tenantId);
    this.tenantRequested.emit(tenantId);
  }

  protected controlInvalid(): boolean {
    const control = this.lookupForm.controls.tenantId;

    return control.invalid && control.touched;
  }

  protected toneForStatus(status: string | null | undefined) {
    return tenantStatusTone(status);
  }

  protected labelForStatus(status: string | null | undefined): string {
    return humanizeTenantStatus(status);
  }

  protected shortId(value: string | null | undefined): string {
    return compactId(value);
  }

  protected describeRecentSource(source: TenantRecentRecord['source']): string {
    return describeTouchSource(source);
  }
}
