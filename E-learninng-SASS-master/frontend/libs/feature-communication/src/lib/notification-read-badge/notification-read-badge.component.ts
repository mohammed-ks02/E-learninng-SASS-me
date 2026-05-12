import { Component, computed, input } from '@angular/core';
import { StatusBadgeComponent } from '@frontend/ui';
import { CommunicationNotificationRecord } from '../communication.models';
import {
  isUnreadNotification,
  notificationReadTone,
} from '../communication.utils';

@Component({
  selector: 'lib-notification-read-badge',
  imports: [StatusBadgeComponent],
  template: `<lib-status-badge [label]="label()" [tone]="tone()"></lib-status-badge>`,
})
export class NotificationReadBadgeComponent {
  readonly notification = input.required<CommunicationNotificationRecord>();
  protected readonly label = computed(() =>
    isUnreadNotification(this.notification()) ? 'Unread' : 'Read',
  );
  protected readonly tone = computed(() =>
    notificationReadTone(this.notification()),
  );
}
