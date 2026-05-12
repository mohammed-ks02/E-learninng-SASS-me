import { Component, inject, output } from '@angular/core';
import {
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AuditFacade } from '../audit.facade';
import { AuditLogRecord, AuditSearchQuery } from '../audit.models';
import { AuditFilterBarComponent } from '../audit-filter-bar/audit-filter-bar.component';
import {
  auditEntityLabel,
  compactId,
  formatDateTime,
  humanizeAuditValue,
} from '../audit.utils';

@Component({
  selector: 'lib-audit-search-page',
  imports: [
    AuditFilterBarComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './audit-search-page.component.html',
  styleUrl: './audit-search-page.component.css',
})
export class AuditSearchPageComponent {
  private readonly facade = inject(AuditFacade);

  readonly queryChanged = output<AuditSearchQuery>();
  readonly auditSelected = output<string>();
  readonly vm = this.facade.vm;
  protected readonly compactId = compactId;

  protected updateQuery(query: AuditSearchQuery): void {
    this.queryChanged.emit(query);
  }

  protected requestPage(page: number): void {
    this.queryChanged.emit({
      ...this.vm().searchQuery,
      page,
    });
  }

  protected openAudit(auditLog: AuditLogRecord): void {
    this.facade.selectAudit(auditLog);
    this.auditSelected.emit(auditLog.id);
  }

  protected noticeTitle(): string {
    switch (this.vm().searchState.status) {
      case 'loading':
        return this.vm().searchState.page?.content?.length
          ? 'Refreshing audit search'
          : 'Loading audit search';
      case 'idle':
        return 'Audit search access required';
      case 'empty':
        return 'No audit rows found';
      case 'error':
        return 'Audit search unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().searchState.status) {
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

  protected actorRoleLabel(auditLog: AuditLogRecord): string {
    return humanizeAuditValue(auditLog.actorRole);
  }
}
