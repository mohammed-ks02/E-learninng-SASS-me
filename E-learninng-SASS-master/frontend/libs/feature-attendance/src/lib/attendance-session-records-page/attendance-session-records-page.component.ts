import { Component } from '@angular/core';
import { SurfacePanelComponent } from '@frontend/ui';

@Component({
  selector: 'lib-attendance-session-records-page',
  imports: [SurfacePanelComponent],
  template: `
    <lib-surface-panel
      eyebrow="attendance"
      title="Attendance records"
      summary="Attendance record review scaffolding is still being finalized."
      badge="Pending"
    ></lib-surface-panel>
  `,
})
export class AttendanceSessionRecordsPageComponent {}
