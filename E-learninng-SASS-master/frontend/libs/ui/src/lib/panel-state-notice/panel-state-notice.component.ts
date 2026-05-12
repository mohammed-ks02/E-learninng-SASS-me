import { Component, input } from '@angular/core';
import { StatusBadgeTone } from '../status-badge/status-badge.component';

@Component({
  selector: 'lib-panel-state-notice',
  imports: [],
  templateUrl: './panel-state-notice.component.html',
  styleUrl: './panel-state-notice.component.css',
})
export class PanelStateNoticeComponent {
  readonly title = input.required<string>();
  readonly body = input('');
  readonly tone = input<StatusBadgeTone>('neutral');
}
