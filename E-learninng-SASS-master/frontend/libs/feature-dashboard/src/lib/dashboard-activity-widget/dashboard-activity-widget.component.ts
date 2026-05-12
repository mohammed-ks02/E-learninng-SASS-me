import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import {
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import {
  DashboardActivityItem,
  DashboardListWidgetData,
  DashboardWidgetState,
} from '../dashboard.models';

@Component({
  selector: 'lib-dashboard-activity-widget',
  imports: [
    PanelStateNoticeComponent,
    RouterLink,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './dashboard-activity-widget.component.html',
  styleUrl: './dashboard-activity-widget.component.css',
})
export class DashboardActivityWidgetComponent {
  readonly eyebrow = input('');
  readonly title = input.required<string>();
  readonly badge = input('');
  readonly state = input.required<DashboardWidgetState<DashboardListWidgetData>>();

  protected hasRoute(item: DashboardActivityItem): boolean {
    return typeof item.routePath === 'string' && item.routePath.length > 0;
  }
}
