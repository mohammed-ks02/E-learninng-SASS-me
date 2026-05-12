import { Component, computed, input } from '@angular/core';
import { StatusBadgeComponent } from '@frontend/ui';
import { AttendanceSessionStatus } from '../attendance.models';
import {
  sessionStatusLabel,
  sessionStatusTone,
} from '../attendance.utils';

@Component({
  selector: 'lib-attendance-session-status-badge',
  imports: [StatusBadgeComponent],
  template: `<lib-status-badge [label]="label()" [tone]="tone()"></lib-status-badge>`,
})
export class AttendanceSessionStatusBadgeComponent {
  readonly status = input.required<AttendanceSessionStatus>();
  protected readonly label = computed(() => sessionStatusLabel(this.status()));
  protected readonly tone = computed(() => sessionStatusTone(this.status()));
}
