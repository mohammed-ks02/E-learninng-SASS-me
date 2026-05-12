import { Component, inject, output } from '@angular/core';
import {
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AuditFacade } from '../audit.facade';
import { AuditLogRecord, AuditTimelineQuery } from '../audit.models';
import {
  auditEntityLabel,
  compactId,
  formatDateTime,
  humanizeAuditValue,
} from '../audit.utils';

@Component({
  selector: 'lib-audit-timeline-page',
  imports: [
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './audit-timeline-page.component.html',
  styleUrl: './audit-timeline-page.component.css',
})
export class AuditTimelinePageComponent {
  private readonly facade = inject(AuditFacade);

  readonly queryChanged = output<AuditTimelineQuery>();
  readonly auditSelected = output<string>();
  readonly vm = this.facade.vm;
  protected readonly compactId = compactId;

  protected requestPage(page: number): void {
    this.queryChanged.emit({
      ...this.vm().timelineQuery,
      page,
    });
  }

  protected openAudit(auditLog: AuditLogRecord): void {
    this.facade.selectAudit(auditLog);
    this.auditSelected.emit(auditLog.id);
  }

  protected noticeTitle(): string {
    switch (this.vm().timelineState.status) {
      case 'loading':
        return this.vm().timelineState.page?.content?.length
          ? 'Refreshing timeline'
          : 'Loading timeline';
      case 'idle':
        return 'Correlation timeline required';
      case 'empty':
        return 'No timeline rows found';
      case 'error':
        return 'Timeline unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().timelineState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected occurredAtLabel(auditLog: AuditLogRecord): string {
    return formatDateTime(auditLog.occurredAt);
  }

  protected actionLabel(auditLog: AuditLogRecord): string {
    return humanizeAuditValue(auditLog.action);
  }

  protected entityLabel(auditLog: AuditLogRecord): string {
    return auditEntityLabel(auditLog);
  }
}
