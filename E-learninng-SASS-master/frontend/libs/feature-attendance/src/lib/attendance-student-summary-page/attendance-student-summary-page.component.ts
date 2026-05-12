import { Component } from '@angular/core';
import { SurfacePanelComponent } from '@frontend/ui';

@Component({
  selector: 'lib-attendance-student-summary-page',
  imports: [SurfacePanelComponent],
  template: `
    <lib-surface-panel
      eyebrow="attendance"
      title="Student attendance summary"
      summary="Attendance summary scaffolding is still being finalized."
      badge="Pending"
    ></lib-surface-panel>
  `,
})
export class AttendanceStudentSummaryPageComponent {}
