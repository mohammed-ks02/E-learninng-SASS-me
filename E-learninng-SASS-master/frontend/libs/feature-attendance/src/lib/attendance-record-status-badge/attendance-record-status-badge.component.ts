import { Component, computed, input } from '@angular/core';
import { StatusBadgeComponent } from '@frontend/ui';
import { AttendanceRecordStatus } from '../attendance.models';
import {
  attendanceStatusLabel,
  attendanceStatusTone,
} from '../attendance.utils';

@Component({
  selector: 'lib-attendance-record-status-badge',
  imports: [StatusBadgeComponent],
  template: `<lib-status-badge [label]="label()" [tone]="tone()"></lib-status-badge>`,
})
export class AttendanceRecordStatusBadgeComponent {
  readonly status = input.required<AttendanceRecordStatus>();
  protected readonly label = computed(() => attendanceStatusLabel(this.status()));
  protected readonly tone = computed(() => attendanceStatusTone(this.status()));
}
