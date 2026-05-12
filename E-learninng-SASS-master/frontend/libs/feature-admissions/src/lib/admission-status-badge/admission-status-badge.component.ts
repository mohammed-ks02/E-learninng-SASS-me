import { Component, computed, input } from '@angular/core';
import { StatusBadgeComponent } from '@frontend/ui';
import { AdmissionStatus } from '../admissions.models';
import {
  admissionStatusLabel,
  admissionStatusTone,
} from '../admissions.utils';

@Component({
  selector: 'lib-admission-status-badge',
  imports: [StatusBadgeComponent],
  template: `<lib-status-badge [label]="label()" [tone]="tone()"></lib-status-badge>`,
})
export class AdmissionStatusBadgeComponent {
  readonly status = input.required<AdmissionStatus>();
  protected readonly label = computed(() => admissionStatusLabel(this.status()));
  protected readonly tone = computed(() => admissionStatusTone(this.status()));
}
