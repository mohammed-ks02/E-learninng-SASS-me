import { Component, input, output } from '@angular/core';
import { StatusBadgeComponent, StatusBadgeTone } from '../status-badge/status-badge.component';

export interface ActivityFeedItem {
  id: string;
  title: string;
  body?: string;
  meta?: string;
  timestamp?: string;
  badgeLabel?: string;
  badgeTone?: StatusBadgeTone;
  clickable?: boolean;
}

@Component({
  selector: 'lib-activity-feed',
  imports: [StatusBadgeComponent],
  templateUrl: './activity-feed.component.html',
  styleUrl: './activity-feed.component.css',
})
export class ActivityFeedComponent {
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly items = input<readonly ActivityFeedItem[]>([]);
  readonly emptyLabel = input('No recent activity yet.');
  readonly itemSelected = output<string>();

  protected selectItem(item: ActivityFeedItem): void {
    if (!item.clickable) {
      return;
    }

    this.itemSelected.emit(item.id);
  }
}
