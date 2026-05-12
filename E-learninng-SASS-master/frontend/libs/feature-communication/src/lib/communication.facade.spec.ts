import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of } from 'rxjs';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { CommunicationApiService } from './communication.api.service';
import { CommunicationFacade } from './communication.facade';
import {
  CommunicationConversationRecord,
  CommunicationMessageRecord,
  CommunicationNotificationRecord,
} from './communication.models';

function createReadySession(
  roles: readonly AuthSessionSnapshot['roles'] = ['TEACHER'],
): AuthSessionSnapshot {
  return {
    appId: 'school',
    status: 'ready',
    isAuthenticated: true,
    actorId: 'teacher-1',
    accessToken: 'token',
    roles,
    tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
    activeTenant: {
      scope: 'tenant',
      tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
      source: 'session',
    },
  };
}

function createPageResult<T>(
  content: readonly T[],
  page = 0,
  size = 10,
) {
  return {
    content,
    page,
    size,
    totalElements: content.length,
    totalPages: content.length ? 1 : 0,
    hasPrevious: false,
    hasNext: false,
    isEmpty: content.length === 0,
  };
}

describe('CommunicationFacade', () => {
  const session = signal<AuthSessionSnapshot>(createReadySession());
  const tenantId = signal('01ARZ3NDEKTSV4RRFFQ69G5FAV');
  const api = {
    listNotifications: jest.fn(),
    markNotificationRead: jest.fn(),
    markAllNotificationsRead: jest.fn(),
    listConversations: jest.fn(),
    createConversation: jest.fn(),
    listMessages: jest.fn(),
    createMessage: jest.fn(),
  };

  let notifications: CommunicationNotificationRecord[];
  let conversations: CommunicationConversationRecord[];
  let messagesByConversation: Record<string, CommunicationMessageRecord[]>;

  beforeEach(() => {
    session.set(createReadySession());
    tenantId.set('01ARZ3NDEKTSV4RRFFQ69G5FAV');

    notifications = [
      {
        id: 'notification-1',
        tenantId: tenantId(),
        recipientId: 'teacher-1',
        type: 'ADMISSION_SUBMITTED',
        title: 'Admission waiting for review',
        body: 'One application entered the queue.',
        entityType: 'ADMISSION',
        entityId: 'admission-1',
        readAt: null,
        createdAt: '2026-03-29T08:00:00Z',
      },
      {
        id: 'notification-2',
        tenantId: tenantId(),
        recipientId: 'direction-1',
        type: 'PAYMENT_RECORDED',
        title: 'Payment recorded',
        body: 'A family payment cleared.',
        entityType: 'INVOICE',
        entityId: 'invoice-1',
        readAt: null,
        createdAt: '2026-03-29T09:00:00Z',
      },
      {
        id: 'notification-3',
        tenantId: tenantId(),
        recipientId: 'teacher-1',
        type: 'CONVERSATION_REPLY',
        title: 'Parent replied',
        body: 'Conversation updated.',
        entityType: 'CONVERSATION',
        entityId: 'conversation-1',
        readAt: null,
        createdAt: '2026-03-29T10:00:00Z',
      },
    ];

    conversations = [
      {
        id: 'conversation-1',
        tenantId: tenantId(),
        parentId: 'parent-1',
        teacherId: 'teacher-1',
        studentId: 'student-1',
        subject: 'Attendance follow-up',
        lastMessageAt: '2026-03-29T09:30:00Z',
        createdAt: '2026-03-29T08:30:00Z',
      },
    ];

    messagesByConversation = {
      'conversation-1': [
        {
          id: 'message-1',
          tenantId: tenantId(),
          conversationId: 'conversation-1',
          senderId: 'parent-1',
          senderRole: 'PARENT',
          body: 'Can we review yesterday attendance?',
          mediaId: null,
          readAt: null,
          createdAt: '2026-03-29T09:15:00Z',
        },
      ],
    };

    api.listNotifications.mockReset();
    api.markNotificationRead.mockReset();
    api.markAllNotificationsRead.mockReset();
    api.listConversations.mockReset();
    api.createConversation.mockReset();
    api.listMessages.mockReset();
    api.createMessage.mockReset();

    api.listNotifications.mockImplementation(() =>
      of(createPageResult(notifications)),
    );
    api.markNotificationRead.mockImplementation((notificationId: string) => {
      const notification = notifications.find((candidate) => candidate.id === notificationId);

      if (!notification) {
        throw new Error(`Notification ${notificationId} not found in test data.`);
      }

      const updatedNotification = {
        ...notification,
        readAt: '2026-03-29T11:00:00Z',
      };

      notifications = notifications.map((candidate) =>
        candidate.id === updatedNotification.id ? updatedNotification : candidate,
      );

      return of(updatedNotification);
    });
    api.markAllNotificationsRead.mockImplementation(() => {
      const updatedCount = notifications.filter(
        (notification) =>
          notification.recipientId === session().actorId && notification.readAt === null,
      ).length;

      notifications = notifications.map((notification) =>
        notification.recipientId === session().actorId && notification.readAt === null
          ? {
              ...notification,
              readAt: '2026-03-29T11:30:00Z',
            }
          : notification,
      );

      return of(updatedCount);
    });
    api.listConversations.mockImplementation(() =>
      of(createPageResult(conversations)),
    );
    api.createConversation.mockImplementation(
      ({
        teacherId,
        parentId,
        studentId,
        subject,
      }: {
        teacherId: string;
        parentId: string;
        studentId: string;
        subject: string | null;
      }) => {
        const createdConversation: CommunicationConversationRecord = {
          id: 'conversation-2',
          tenantId: tenantId(),
          parentId,
          teacherId,
          studentId,
          subject,
          lastMessageAt: null,
          createdAt: '2026-03-29T12:00:00Z',
        };

        conversations = [createdConversation, ...conversations];
        messagesByConversation[createdConversation.id] = [];

        return of(createdConversation);
      },
    );
    api.listMessages.mockImplementation((conversationId: string) =>
      of(createPageResult(messagesByConversation[conversationId] ?? [], 0, 10)),
    );
    api.createMessage.mockImplementation(
      (
        conversationId: string,
        payload: {
          body: string;
          mediaId: string | null;
        },
      ) => {
        const createdMessage: CommunicationMessageRecord = {
          id: `message-${(messagesByConversation[conversationId] ?? []).length + 1}`,
          tenantId: tenantId(),
          conversationId,
          senderId: session().actorId ?? 'teacher-1',
          senderRole: 'TEACHER',
          body: payload.body,
          mediaId: payload.mediaId,
          readAt: null,
          createdAt: '2026-03-29T12:15:00Z',
        };

        messagesByConversation[conversationId] = [
          ...(messagesByConversation[conversationId] ?? []),
          createdMessage,
        ];
        conversations = conversations.map((conversation) =>
          conversation.id === conversationId
            ? {
                ...conversation,
                lastMessageAt: createdMessage.createdAt,
              }
            : conversation,
        );

        return of(createdMessage);
      },
    );

    TestBed.configureTestingModule({
      providers: [
        CommunicationFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: CommunicationApiService,
          useValue: api,
        },
        {
          provide: AuthSessionFacade,
          useValue: {
            session,
          },
        },
        {
          provide: TenantContextService,
          useValue: {
            tenantId,
          },
        },
      ],
    });
  });

  it('loads notifications for direction sessions without exposing conversation access', () => {
    session.set(createReadySession(['DIRECTION']));
    const facade = TestBed.inject(CommunicationFacade);
    TestBed.flushEffects();

    expect(api.listNotifications).toHaveBeenCalledWith({
      page: 0,
      size: 10,
    });
    expect(api.listConversations).not.toHaveBeenCalled();
    expect(facade.vm().notificationsState.status).toBe('ready');
    expect(facade.vm().canReadConversations).toBe(false);
  });

  it('loads teacher conversations and supports create plus send flows from the facade', async () => {
    const facade = TestBed.inject(CommunicationFacade);
    TestBed.flushEffects();

    facade.selectConversation(conversations[0]);
    TestBed.flushEffects();

    expect(api.listConversations).toHaveBeenCalledWith({
      page: 0,
      size: 10,
    });
    expect(api.listMessages).toHaveBeenCalledWith('conversation-1', 0, 10);
    expect(facade.vm().canSendMessages).toBe(true);

    const conversation = await facade.createConversation({
      teacherId: 'teacher-1',
      parentId: 'parent-2',
      studentId: 'student-2',
      subject: 'Assessment follow-up',
    });
    TestBed.flushEffects();

    const message = await facade.createMessage({
      body: 'Please review the updated assessment note.',
      mediaId: null,
    });
    TestBed.flushEffects();

    expect(conversation?.id).toBe('conversation-2');
    expect(api.createConversation).toHaveBeenCalledWith({
      teacherId: 'teacher-1',
      parentId: 'parent-2',
      studentId: 'student-2',
      subject: 'Assessment follow-up',
    });
    expect(api.createMessage).toHaveBeenCalledWith('conversation-2', {
      body: 'Please review the updated assessment note.',
      mediaId: null,
    });
    expect(message?.conversationId).toBe('conversation-2');
    expect(facade.vm().selectedConversationId).toBe('conversation-2');
    expect(facade.vm().actionNotice).toContain('Message posted');
  });

  it('patches notification read-state locally while keeping other recipients untouched', async () => {
    const facade = TestBed.inject(CommunicationFacade);
    TestBed.flushEffects();

    const ownUnread = facade.vm().notificationsState.page?.content[0];
    const otherUnread = facade.vm().notificationsState.page?.content[1];

    expect(ownUnread?.readAt).toBeNull();
    expect(otherUnread?.readAt).toBeNull();

    await facade.markNotificationRead(ownUnread as CommunicationNotificationRecord);
    await facade.markAllNotificationsRead();
    TestBed.flushEffects();

    const currentPage = facade.vm().notificationsState.page?.content ?? [];
    const updatedOwnRead = currentPage.find(
      (notification) => notification.id === 'notification-1',
    );
    const updatedOwnBulkRead = currentPage.find(
      (notification) => notification.id === 'notification-3',
    );
    const updatedOtherRecipient = currentPage.find(
      (notification) => notification.id === 'notification-2',
    );

    expect(api.markNotificationRead).toHaveBeenCalledWith('notification-1');
    expect(api.markAllNotificationsRead).toHaveBeenCalled();
    expect(updatedOwnRead?.readAt).toBe('2026-03-29T11:00:00Z');
    expect(updatedOwnBulkRead?.readAt).not.toBeNull();
    expect(updatedOtherRecipient?.readAt).toBeNull();
  });
});
