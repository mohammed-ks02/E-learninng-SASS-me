import { Component, input, output } from '@angular/core';
import { PanelStateNoticeComponent } from '../panel-state-notice/panel-state-notice.component';
import { JsonViewerComponent } from '../json-viewer/json-viewer.component';
import {
  EntityDrawerComponent,
  EntityDrawerFact,
} from '../entity-drawer/entity-drawer.component';
import {
  StatusBadgeTone,
} from '../status-badge/status-badge.component';

export interface AuditSidePanelPayload {
  title: string;
  value: unknown;
  emptyLabel?: string;
  collapsedLines?: number;
}

@Component({
  selector: 'lib-audit-side-panel',
  imports: [EntityDrawerComponent, JsonViewerComponent, PanelStateNoticeComponent],
  templateUrl: './audit-side-panel.component.html',
  styleUrl: './audit-side-panel.component.css',
})
export class AuditSidePanelComponent {
  readonly open = input(false);
  readonly eyebrow = input('Audit review');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly statusLabel = input('');
  readonly statusTone = input<StatusBadgeTone>('neutral');
  readonly facts = input<readonly EntityDrawerFact[]>([]);
  readonly payloads = input<readonly AuditSidePanelPayload[]>([]);
  readonly noticeTitle = input('');
  readonly noticeBody = input('');
  readonly noticeTone = input<StatusBadgeTone>('neutral');
  readonly primaryActionLabel = input('');
  readonly secondaryActionLabel = input('');

  readonly closed = output<void>();
  readonly primaryActionRequested = output<void>();
  readonly secondaryActionRequested = output<void>();

  protected requestClose(): void {
    this.closed.emit();
  }

  protected requestPrimaryAction(): void {
    this.primaryActionRequested.emit();
  }

  protected requestSecondaryAction(): void {
    this.secondaryActionRequested.emit();
  }
}
