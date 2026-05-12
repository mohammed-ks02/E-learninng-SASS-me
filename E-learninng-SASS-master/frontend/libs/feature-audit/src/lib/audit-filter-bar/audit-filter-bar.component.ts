import { Component, effect, inject, input, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
} from '@angular/forms';
import { StatusBadgeComponent } from '@frontend/ui';
import { AuditSearchQuery } from '../audit.models';
import {
  DEFAULT_AUDIT_SEARCH_QUERY,
  fromDateTimeLocalValue,
  normalizeAuditText,
  toDateTimeLocalValue,
} from '../audit.utils';

@Component({
  selector: 'lib-audit-filter-bar',
  imports: [ReactiveFormsModule, StatusBadgeComponent],
  templateUrl: './audit-filter-bar.component.html',
  styleUrl: './audit-filter-bar.component.css',
})
export class AuditFilterBarComponent {
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly query = input.required<AuditSearchQuery>();
  readonly canFilterTenant = input(false);
  readonly lockedTenantId = input<string | null>(null);
  readonly queryChanged = output<AuditSearchQuery>();

  protected readonly form = this.formBuilder.group({
    tenantId: this.formBuilder.control(''),
    actorId: this.formBuilder.control(''),
    action: this.formBuilder.control(''),
    entityType: this.formBuilder.control(''),
    entityId: this.formBuilder.control(''),
    correlationId: this.formBuilder.control(''),
    from: this.formBuilder.control(''),
    to: this.formBuilder.control(''),
  });

  constructor() {
    effect(() => {
      const query = this.query();

      this.form.reset(
        {
          tenantId: query.tenantId ?? '',
          actorId: query.actorId ?? '',
          action: query.action ?? '',
          entityType: query.entityType ?? '',
          entityId: query.entityId ?? '',
          correlationId: query.correlationId ?? '',
          from: toDateTimeLocalValue(query.from),
          to: toDateTimeLocalValue(query.to),
        },
        { emitEvent: false },
      );
    });
  }

  protected submit(): void {
    this.queryChanged.emit({
      tenantId: this.canFilterTenant()
        ? normalizeAuditText(this.form.controls.tenantId.getRawValue())
        : null,
      actorId: normalizeAuditText(this.form.controls.actorId.getRawValue()),
      action: normalizeAuditText(this.form.controls.action.getRawValue()),
      entityType: normalizeAuditText(this.form.controls.entityType.getRawValue()),
      entityId: normalizeAuditText(this.form.controls.entityId.getRawValue()),
      correlationId: normalizeAuditText(
        this.form.controls.correlationId.getRawValue(),
      ),
      from: fromDateTimeLocalValue(this.form.controls.from.getRawValue()),
      to: fromDateTimeLocalValue(this.form.controls.to.getRawValue()),
      page: 0,
      size: this.query().size,
    });
  }

  protected clear(): void {
    this.queryChanged.emit({
      ...DEFAULT_AUDIT_SEARCH_QUERY,
      size: this.query().size,
    });
  }
}
