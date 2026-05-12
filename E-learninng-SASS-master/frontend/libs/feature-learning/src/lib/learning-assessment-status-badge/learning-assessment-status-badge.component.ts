import { Component, computed, input } from '@angular/core';
import { StatusBadgeComponent } from '@frontend/ui';
import {
  assessmentPublicationLabel,
  assessmentPublicationTone,
} from '../learning.utils';

@Component({
  selector: 'lib-learning-assessment-status-badge',
  imports: [StatusBadgeComponent],
  template: `<lib-status-badge [label]="label()" [tone]="tone()"></lib-status-badge>`,
})
export class LearningAssessmentStatusBadgeComponent {
  readonly published = input.required<boolean>();
  protected readonly label = computed(() =>
    assessmentPublicationLabel(this.published()),
  );
  protected readonly tone = computed(() =>
    assessmentPublicationTone(this.published()),
  );
}
