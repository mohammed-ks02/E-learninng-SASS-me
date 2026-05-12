import { Component, inject } from '@angular/core';
import {
  StatCardComponent,
  StatusBadgeComponent,
} from '@frontend/ui';
import { DashboardActivityWidgetComponent } from '../dashboard-activity-widget/dashboard-activity-widget.component';
import { DashboardAttendanceWidgetComponent } from '../dashboard-attendance-widget/dashboard-attendance-widget.component';
import { SchoolDashboardFacade } from '../school-dashboard.facade';

@Component({
  selector: 'lib-school-dashboard-page',
  imports: [
    DashboardActivityWidgetComponent,
    DashboardAttendanceWidgetComponent,
    StatCardComponent,
    StatusBadgeComponent,
  ],
  providers: [SchoolDashboardFacade],
  templateUrl: './school-dashboard-page.component.html',
  styleUrl: './school-dashboard-page.component.css',
})
export class SchoolDashboardPageComponent {
  private readonly facade = inject(SchoolDashboardFacade);

  readonly vm = this.facade.vm;

  protected reload(): void {
    this.facade.reload();
  }
}
