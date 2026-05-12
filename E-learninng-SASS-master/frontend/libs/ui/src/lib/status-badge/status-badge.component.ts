import { NgClass } from '@angular/common';
import { Component, input } from '@angular/core';

export type StatusBadgeTone =
  | 'neutral'
  | 'accent'
  | 'success'
  | 'warning'
  | 'danger';

export type StatusBadgeSize = 'default' | 'compact';

@Component({
  selector: 'lib-status-badge',
  imports: [NgClass],
  templateUrl: './status-badge.component.html',
  styleUrl: './status-badge.component.css',
})
export class StatusBadgeComponent {
  readonly label = input.required<string>();
  readonly tone = input<StatusBadgeTone>('neutral');
  readonly size = input<StatusBadgeSize>('default');
  readonly dotVisible = input(true);
}
