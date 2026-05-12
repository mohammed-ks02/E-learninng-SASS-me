import { Component, input } from '@angular/core';
import {
  StatusBadgeComponent,
  StatusBadgeTone,
} from '../status-badge/status-badge.component';

export type StatCardTone =
  | 'neutral'
  | 'accent'
  | 'success'
  | 'warning'
  | 'danger';

@Component({
  selector: 'lib-stat-card',
  imports: [StatusBadgeComponent],
  templateUrl: './stat-card.component.html',
  styleUrl: './stat-card.component.css',
})
export class StatCardComponent {
  readonly label = input.required<string>();
  readonly value = input.required<string>();
  readonly note = input('');
  readonly badge = input('');
  readonly trendLabel = input('');
  readonly tone = input<StatCardTone>('neutral');
  readonly badgeTone = input<StatusBadgeTone>('neutral');
}
