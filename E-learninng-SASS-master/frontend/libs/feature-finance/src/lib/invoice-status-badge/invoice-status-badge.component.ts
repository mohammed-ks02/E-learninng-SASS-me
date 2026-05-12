import { Component, computed, input } from '@angular/core';
import { StatusBadgeComponent, StatusBadgeTone } from '@frontend/ui';
import { humanizeEnum } from '../finance.utils';

@Component({
  selector: 'lib-invoice-status-badge',
  imports: [StatusBadgeComponent],
  template: `<lib-status-badge [label]="label()" [tone]="tone()"></lib-status-badge>`,
})
export class InvoiceStatusBadgeComponent {
  readonly status = input.required<string>();
  protected readonly label = computed(() => humanizeEnum(this.status()));
  protected readonly tone = computed<StatusBadgeTone>(() => {
    switch (this.status()) {
      case 'PAID':
        return 'success';
      case 'PARTIALLY_PAID':
        return 'warning';
      case 'OVERDUE':
        return 'danger';
      case 'ISSUED':
        return 'accent';
      default:
        return 'neutral';
    }
  });
}
