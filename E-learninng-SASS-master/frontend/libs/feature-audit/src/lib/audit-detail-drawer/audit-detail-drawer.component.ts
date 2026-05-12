import { Component, computed, input, output } from '@angular/core';
import {
  DrawerPanelComponent,
  JsonViewerComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AuditLogRecord } from '../audit.models';
import {
  auditEntityLabel,
  compactId,
  formatDateTime,
  humanizeAuditValue,
} from '../audit.utils';

@Component({
  selector: 'lib-audit-detail-drawer',
  imports: [
    DrawerPanelComponent,
    JsonViewerComponent,
    PanelStateNoticeComponent,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './audit-detail-drawer.component.html',
  styleUrl: './audit-detail-drawer.component.css',
})
export class AuditDetailDrawerComponent {
  readonly open = input(false);
  readonly audit = input<AuditLogRecord | null>(null);
  readonly closed = output<void>();
  readonly timelineRequested = output<string>();

  protected readonly entityLabel = computed(() =>
    this.audit() ? auditEntityLabel(this.audit() as AuditLogRecord) : 'Audit record',
  );

  protected requestTimeline(): void {
    const correlationId = this.audit()?.correlationId;

    if (!correlationId) {
      return;
    }

    this.timelineRequested.emit(correlationId);
  }

  protected actorRoleLabel(auditLog: AuditLogRecord): string {
    return humanizeAuditValue(auditLog.actorRole);
  }

  protected actionLabel(auditLog: AuditLogRecord): string {
    return humanizeAuditValue(auditLog.action);
  }

  protected occurredAtLabel(auditLog: AuditLogRecord): string {
    return formatDateTime(auditLog.occurredAt);
  }

  protected readonly compactId = compactId;
}
