import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { CommunicationFacade } from '../communication.facade';
import { CommunicationVm } from '../communication.models';
import { CommunicationNotificationsPageComponent } from './communication-notifications-page.component';

function createVm(): CommunicationVm {
  return {
    tenantLabel: 'Tenant 01ARZ3',
    roleLabel: 'TEACHER',
    actorLabel: 'teacher-1',
    actorId: 'teacher-1',
    lastUpdatedLabel: 'Updated Mar 29, 11:00 AM',
    notificationsQuery: {
      page: 0,
      size: 10,
    },
    conversationsQuery: {
      page: 0,
      size: 10,
    },
    selectedConversationId: null,
    selectedConversation: null,
    messagesPage: 0,
    notificationsState: {
      status: 'ready',
      page: {
        content: [
          {
            id: 'notification-1',
            tenantId: 'tenant-1',
            recipientId: 'teacher-1',
            type: 'ADMISSION_SUBMITTED',
            title: 'Admission queued',
            body: 'One application is waiting for review.',
            entityType: 'ADMISSION',
            entityId: 'admission-1',
            readAt: null,
            createdAt: '2026-03-29T08:00:00Z',
          },
          {
            id: 'notification-2',
            tenantId: 'tenant-1',
            recipientId: 'direction-1',
            type: 'PAYMENT_RECORDED',
            title: 'Payment recorded',
            body: 'Payment was recorded for invoice-1.',
            entityType: 'INVOICE',
            entityId: 'invoice-1',
            readAt: null,
            createdAt: '2026-03-29T09:00:00Z',
          },
          {
            id: 'notification-3',
            tenantId: 'tenant-1',
            recipientId: 'teacher-1',
            type: 'CONVERSATION_REPLY',
            title: 'Conversation replied',
            body: 'Parent sent a message.',
            entityType: 'CONVERSATION',
            entityId: 'conversation-1',
            readAt: null,
            createdAt: '2026-03-29T10:00:00Z',
          },
        ],
        page: 0,
        size: 10,
        totalElements: 3,
        totalPages: 1,
        hasPrevious: false,
        hasNext: false,
        isEmpty: false,
      },
      message: '',
    },
    conversationsState: {
      status: 'idle',
      page: null,
      message: '',
    },
    messagesState: {
      status: 'idle',
      page: null,
      message: '',
    },
    notificationActionState: {
      status: 'idle',
      message: '',
    },
    createConversationState: {
      status: 'idle',
      message: '',
    },
    createMessageState: {
      status: 'idle',
      message: '',
    },
    actionNotice: '',
    hasSchoolAdminRole: false,
    hasDirectionRole: false,
    hasTeacherRole: true,
    hasAccountingRole: false,
    showsTenantWideNotifications: false,
    canReadNotifications: true,
    canReadConversations: true,
    canCreateConversations: true,
    canSendMessages: false,
  };
}

describe('CommunicationNotificationsPageComponent', () => {
  const vm = signal<CommunicationVm>(createVm());
  const facade = {
    vm,
    setNotificationsQuery: jest.fn(),
    markNotificationRead: jest.fn(),
    markAllNotificationsRead: jest.fn(),
  };

  beforeEach(async () => {
    vm.set(createVm());
    facade.setNotificationsQuery.mockReset();
    facade.markNotificationRead.mockReset();
    facade.markAllNotificationsRead.mockReset();

    facade.markNotificationRead.mockImplementation(async () => {
      vm.update((currentVm) => ({
        ...currentVm,
        notificationsState: {
          ...currentVm.notificationsState,
          page: currentVm.notificationsState.page
            ? {
                ...currentVm.notificationsState.page,
                content: currentVm.notificationsState.page.content.map((notification) =>
                  notification.id === 'notification-1'
                    ? {
                        ...notification,
                        readAt: '2026-03-29T11:15:00Z',
                      }
                    : notification,
                ),
              }
            : null,
        },
        actionNotice: 'Notification marked as read.',
      }));
      return null;
    });
    facade.markAllNotificationsRead.mockImplementation(async () => {
      vm.update((currentVm) => ({
        ...currentVm,
        notificationsState: {
          ...currentVm.notificationsState,
          page: currentVm.notificationsState.page
            ? {
                ...currentVm.notificationsState.page,
                content: currentVm.notificationsState.page.content.map((notification) =>
                  notification.recipientId === currentVm.actorId
                    ? {
                        ...notification,
                        readAt: notification.readAt ?? '2026-03-29T11:30:00Z',
                      }
                    : notification,
                ),
              }
            : null,
        },
        actionNotice: 'Marked 2 notifications as read.',
      }));
      return 2;
    });

    await TestBed.configureTestingModule({
      imports: [CommunicationNotificationsPageComponent],
      providers: [
        {
          provide: CommunicationFacade,
          useValue: facade,
        },
      ],
    }).compileComponents();
  });

  it('shows per-row mark-read actions only for unread notifications owned by the current actor', async () => {
    const fixture = TestBed.createComponent(CommunicationNotificationsPageComponent);
    fixture.detectChanges();

    expect(countButtons(fixture.nativeElement as HTMLElement, 'Mark read')).toBe(2);

    clickButton(fixture.nativeElement as HTMLElement, 'Mark read');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(facade.markNotificationRead).toHaveBeenCalledWith(
      expect.objectContaining({
        id: 'notification-1',
      }),
    );
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Already read');
    expect(countButtons(fixture.nativeElement as HTMLElement, 'Mark read')).toBe(1);
  });

  it('updates the unread summary after the bulk read action completes', async () => {
    const fixture = TestBed.createComponent(CommunicationNotificationsPageComponent);
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Mark all read');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(facade.markAllNotificationsRead).toHaveBeenCalled();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('1 visible unread');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Notification state updated',
    );
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}

function countButtons(root: HTMLElement, label: string): number {
  return Array.from(root.querySelectorAll('button')).filter(
    (candidate) => candidate.textContent?.trim() === label,
  ).length;
}
