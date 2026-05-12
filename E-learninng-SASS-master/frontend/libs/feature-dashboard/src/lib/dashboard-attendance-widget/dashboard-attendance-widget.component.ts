import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import {
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import {
  DashboardAttendanceItem,
  DashboardAttendanceWidgetData,
  DashboardWidgetState,
} from '../dashboard.models';

@Component({
  selector: 'lib-dashboard-attendance-widget',
  imports: [
    PanelStateNoticeComponent,
    RouterLink,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './dashboard-attendance-widget.component.html',
  styleUrl: './dashboard-attendance-widget.component.css',
})
export class DashboardAttendanceWidgetComponent {
  readonly eyebrow = input('');
  readonly title = input.required<string>();
  readonly badge = input('');
  readonly state =
    input.required<DashboardWidgetState<DashboardAttendanceWidgetData>>();

  protected hasRoute(item: DashboardAttendanceItem): boolean {
    return typeof item.routePath === 'string' && item.routePath.length > 0;
  }
}
