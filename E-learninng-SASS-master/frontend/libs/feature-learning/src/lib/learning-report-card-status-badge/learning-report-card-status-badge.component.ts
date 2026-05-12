import { Component, computed, input } from '@angular/core';
import { StatusBadgeComponent } from '@frontend/ui';
import {
  reportCardPublicationLabel,
  reportCardPublicationTone,
} from '../learning.utils';

@Component({
  selector: 'lib-learning-report-card-status-badge',
  imports: [StatusBadgeComponent],
  template: `<lib-status-badge [label]="label()" [tone]="tone()"></lib-status-badge>`,
})
export class LearningReportCardStatusBadgeComponent {
  readonly published = input.required<boolean>();
  protected readonly label = computed(() =>
    reportCardPublicationLabel(this.published()),
  );
  protected readonly tone = computed(() =>
    reportCardPublicationTone(this.published()),
  );
}
