import { Component, computed, inject } from '@angular/core';
import {
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { CommunicationFacade } from '../communication.facade';
import { CommunicationNotificationRecord } from '../communication.models';
import { NotificationReadBadgeComponent } from '../notification-read-badge/notification-read-badge.component';
import {
  canMarkNotificationRead,
  compactId,
  formatDateTime,
  humanizeEnum,
  visibleOwnUnreadCount,
  visibleUnreadCount,
} from '../communication.utils';

@Component({
  selector: 'lib-communication-notifications-page',
  imports: [
    NotificationReadBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './communication-notifications-page.component.html',
  styleUrl: './communication-notifications-page.component.css',
})
export class CommunicationNotificationsPageComponent {
  private readonly facade = inject(CommunicationFacade);

  readonly vm = this.facade.vm;
  protected readonly compactId = compactId;
  protected readonly visibleUnread = computed(() =>
    visibleUnreadCount(this.vm().notificationsState.page?.content ?? []),
  );
  protected readonly visibleOwnUnread = computed(() =>
    visibleOwnUnreadCount(
      this.vm().notificationsState.page?.content ?? [],
      this.vm().actorId,
    ),
  );

  protected requestPage(page: number): void {
    this.facade.setNotificationsQuery({
      ...this.vm().notificationsQuery,
      page,
    });
  }

  protected async markRead(
    notification: CommunicationNotificationRecord,
  ): Promise<void> {
    await this.facade.markNotificationRead(notification);
  }

  protected async markAllRead(): Promise<void> {
    await this.facade.markAllNotificationsRead();
  }

  protected canMarkRead(notification: CommunicationNotificationRecord): boolean {
    return canMarkNotificationRead(notification, this.vm().actorId);
  }

  protected noticeTitle(): string {
    switch (this.vm().notificationsState.status) {
      case 'loading':
        return this.vm().notificationsState.page?.content?.length
          ? 'Refreshing notifications'
          : 'Loading notifications';
      case 'idle':
        return 'Notification access required';
      case 'empty':
        return 'No notifications found';
      case 'error':
        return 'Notification queue unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().notificationsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected createdAtLabel(notification: CommunicationNotificationRecord): string {
    return formatDateTime(notification.createdAt);
  }

  protected readAtLabel(notification: CommunicationNotificationRecord): string {
    return formatDateTime(notification.readAt);
  }

  protected typeLabel(notification: CommunicationNotificationRecord): string {
    return humanizeEnum(notification.type);
  }
}
