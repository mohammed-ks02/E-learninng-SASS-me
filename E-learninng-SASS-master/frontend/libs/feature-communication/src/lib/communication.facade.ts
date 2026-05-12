import { isPlatformBrowser } from '@angular/common';
import {
  PLATFORM_ID,
  computed,
  effect,
  inject,
  Injectable,
  signal,
  untracked,
} from '@angular/core';
import { ApiRequestError, mapUnknownError } from '@frontend/api-client';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { ApiPageResult } from '@frontend/shared-models';
import { firstValueFrom } from 'rxjs';
import { CommunicationApiService } from './communication.api.service';
import {
  CommunicationConversationRecord,
  CommunicationConversationsQuery,
  CommunicationMessageRecord,
  CommunicationNotificationRecord,
  CommunicationNotificationsQuery,
  CommunicationVm,
  CreateCommunicationConversationPayload,
  CreateCommunicationMessagePayload,
  PaginatedResourceState,
  ResourceActionState,
} from './communication.models';
import {
  DEFAULT_COMMUNICATION_CONVERSATIONS_QUERY,
  DEFAULT_COMMUNICATION_MESSAGES_PAGE_SIZE,
  DEFAULT_COMMUNICATION_NOTIFICATIONS_QUERY,
  canTeacherSendToConversation,
  compactId,
  sameConversationsQuery,
  sameNotificationsQuery,
} from './communication.utils';

const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class CommunicationFacade {
  private readonly api = inject(CommunicationApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly notificationsQuery = signal<CommunicationNotificationsQuery>(
    DEFAULT_COMMUNICATION_NOTIFICATIONS_QUERY,
  );
  private readonly conversationsQuery = signal<CommunicationConversationsQuery>(
    DEFAULT_COMMUNICATION_CONVERSATIONS_QUERY,
  );
  private readonly selectedConversationId = signal<string | null>(null);
  private readonly selectedConversationSnapshot =
    signal<CommunicationConversationRecord | null>(null);
  private readonly messagesPage = signal(0);
  private readonly notificationsReload = signal(0);
  private readonly conversationsReload = signal(0);
  private readonly messagesReload = signal(0);
  private readonly lastUpdatedAt = signal<Date | null>(null);
  private readonly actionNotice = signal('');

  private readonly notificationsState = signal<
    PaginatedResourceState<CommunicationNotificationRecord>
  >(
    createIdlePaginatedState(
      'Notifications load after the browser session resolves the tenant context.',
    ),
  );
  private readonly conversationsState = signal<
    PaginatedResourceState<CommunicationConversationRecord>
  >(
    createIdlePaginatedState(
      'Conversations load after the browser session resolves the tenant context.',
    ),
  );
  private readonly messagesState = signal<
    PaginatedResourceState<CommunicationMessageRecord>
  >(
    createIdlePaginatedState('Select one conversation to inspect its message thread.'),
  );
  private readonly notificationActionState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly createConversationState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly createMessageState = signal<ResourceActionState>(
    createIdleActionState(),
  );

  readonly vm = computed<CommunicationVm>(() => {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();
    const hasSchoolAdminRole = session.roles.includes('SCHOOL_ADMIN');
    const hasDirectionRole = session.roles.includes('DIRECTION');
    const hasTeacherRole = session.roles.includes('TEACHER');
    const hasAccountingRole = session.roles.includes('ACCOUNTING');
    const showsTenantWideNotifications = hasSchoolAdminRole || hasDirectionRole;
    const selectedConversation =
      this.conversationsState()
        .page?.content.find(
          (candidate) => candidate.id === this.selectedConversationId(),
        ) ?? this.selectedConversationSnapshot();

    return {
      tenantLabel: tenantId ? `Tenant ${compactId(tenantId)}` : 'Tenant pending',
      roleLabel:
        session.roles.length > 0 ? session.roles.join(', ') : 'No active role',
      actorLabel: session.actorId ? compactId(session.actorId) : 'Actor pending',
      actorId: session.actorId,
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first communication sync'
          : 'Loads after browser hydration',
      notificationsQuery: this.notificationsQuery(),
      conversationsQuery: this.conversationsQuery(),
      selectedConversationId: this.selectedConversationId(),
      selectedConversation,
      messagesPage: this.messagesPage(),
      notificationsState: this.notificationsState(),
      conversationsState: this.conversationsState(),
      messagesState: this.messagesState(),
      notificationActionState: this.notificationActionState(),
      createConversationState: this.createConversationState(),
      createMessageState: this.createMessageState(),
      actionNotice: this.actionNotice(),
      hasSchoolAdminRole,
      hasDirectionRole,
      hasTeacherRole,
      hasAccountingRole,
      showsTenantWideNotifications,
      canReadNotifications:
        hasSchoolAdminRole || hasDirectionRole || hasTeacherRole || hasAccountingRole,
      canReadConversations: hasSchoolAdminRole || hasTeacherRole,
      canCreateConversations: hasTeacherRole,
      canSendMessages: canTeacherSendToConversation(
        selectedConversation,
        session.actorId,
      ),
    };
  });

  constructor() {
    this.initializeNotificationsEffect();
    this.initializeConversationsEffect();
    this.initializeMessagesEffect();
  }

  setNotificationsQuery(nextQuery: CommunicationNotificationsQuery): void {
    if (sameNotificationsQuery(this.notificationsQuery(), nextQuery)) {
      return;
    }

    this.notificationsQuery.set(nextQuery);
  }

  setConversationsQuery(nextQuery: CommunicationConversationsQuery): void {
    if (sameConversationsQuery(this.conversationsQuery(), nextQuery)) {
      return;
    }

    this.conversationsQuery.set(nextQuery);
  }

  setConversationId(conversationId: string | null): void {
    if (conversationId === this.selectedConversationId()) {
      return;
    }

    this.selectedConversationId.set(conversationId);
    this.messagesPage.set(0);
    this.actionNotice.set('');
    this.resetActionState('createMessage');

    if (!conversationId) {
      this.selectedConversationSnapshot.set(null);
      return;
    }

    if (this.selectedConversationSnapshot()?.id !== conversationId) {
      this.selectedConversationSnapshot.set(null);
    }
  }

  selectConversation(conversation: CommunicationConversationRecord | null): void {
    this.selectedConversationSnapshot.set(conversation);
    this.setConversationId(conversation?.id ?? null);
  }

  setMessagesPage(page: number): void {
    this.messagesPage.set(Math.max(0, Math.trunc(page)));
  }

  refreshNotifications(): void {
    this.notificationsReload.update((value) => value + 1);
  }

  refreshConversations(): void {
    this.conversationsReload.update((value) => value + 1);
  }

  refreshCurrentConversation(): void {
    this.conversationsReload.update((value) => value + 1);
    this.messagesReload.update((value) => value + 1);
  }

  resetActionState(
    action: 'notifications' | 'createConversation' | 'createMessage',
  ): void {
    switch (action) {
      case 'notifications':
        this.notificationActionState.set(createIdleActionState());
        return;
      case 'createConversation':
        this.createConversationState.set(createIdleActionState());
        return;
      case 'createMessage':
        this.createMessageState.set(createIdleActionState());
        return;
    }
  }

  async markNotificationRead(
    notification: CommunicationNotificationRecord,
  ): Promise<CommunicationNotificationRecord | null> {
    const actorId = this.vm().actorId;

    if (!actorId || notification.recipientId !== actorId || notification.readAt) {
      this.notificationActionState.set(
        createErrorActionState(
          'Only unread notifications assigned to the current session can be marked as read.',
        ),
      );
      return null;
    }

    this.actionNotice.set('');
    this.notificationActionState.set(createSubmittingActionState());

    try {
      const updatedNotification = await firstValueFrom(
        this.api.markNotificationRead(notification.id),
      );

      this.notificationActionState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.patchNotification(updatedNotification);
      this.actionNotice.set('Notification marked as read.');
      return updatedNotification;
    } catch (error) {
      this.notificationActionState.set(
        createErrorActionState(
          formatCommunicationError(error, 'Notification update failed.'),
        ),
      );
      return null;
    }
  }

  async markAllNotificationsRead(): Promise<number> {
    if (!this.vm().canReadNotifications) {
      this.notificationActionState.set(
        createErrorActionState('Notification access requires a school session.'),
      );
      return 0;
    }

    this.actionNotice.set('');
    this.notificationActionState.set(createSubmittingActionState());

    try {
      const updatedCount = await firstValueFrom(this.api.markAllNotificationsRead());
      const readAt = new Date().toISOString();

      this.notificationActionState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.patchAllVisibleOwnNotificationsRead(readAt);
      this.actionNotice.set(
        updatedCount > 0
          ? `Marked ${updatedCount} notification${updatedCount === 1 ? '' : 's'} as read.`
          : 'No unread notifications matched the current session.',
      );
      return updatedCount;
    } catch (error) {
      this.notificationActionState.set(
        createErrorActionState(
          formatCommunicationError(error, 'Bulk notification update failed.'),
        ),
      );
      return 0;
    }
  }

  async createConversation(
    payload: CreateCommunicationConversationPayload,
  ): Promise<CommunicationConversationRecord | null> {
    if (!this.vm().canCreateConversations) {
      this.createConversationState.set(
        createErrorActionState('Only teachers can open conversations from school-web.'),
      );
      return null;
    }

    this.actionNotice.set('');
    this.createConversationState.set(createSubmittingActionState());

    try {
      const conversation = await firstValueFrom(
        this.api.createConversation(payload),
      );

      this.createConversationState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.selectedConversationSnapshot.set(conversation);
      this.selectedConversationId.set(conversation.id);
      this.messagesPage.set(0);
      this.actionNotice.set('Conversation ready in the workspace.');
      this.conversationsReload.update((value) => value + 1);
      this.messagesReload.update((value) => value + 1);
      return conversation;
    } catch (error) {
      this.createConversationState.set(
        createErrorActionState(
          formatCommunicationError(error, 'Conversation creation failed.'),
        ),
      );
      return null;
    }
  }

  async createMessage(
    payload: CreateCommunicationMessagePayload,
  ): Promise<CommunicationMessageRecord | null> {
    const selectedConversation = this.vm().selectedConversation;

    if (!selectedConversation) {
      this.createMessageState.set(
        createErrorActionState('Select one conversation before posting a message.'),
      );
      return null;
    }

    if (!this.vm().canSendMessages) {
      this.createMessageState.set(
        createErrorActionState(
          'Only the teacher participant can post messages from school-web.',
        ),
      );
      return null;
    }

    this.actionNotice.set('');
    this.createMessageState.set(createSubmittingActionState());

    try {
      const message = await firstValueFrom(
        this.api.createMessage(selectedConversation.id, payload),
      );

      this.createMessageState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set('Message posted. Conversation history is refreshing.');
      this.conversationsReload.update((value) => value + 1);
      this.messagesReload.update((value) => value + 1);
      return message;
    } catch (error) {
      this.createMessageState.set(
        createErrorActionState(
          formatCommunicationError(error, 'Message delivery failed.'),
        ),
      );
      return null;
    }
  }

  private initializeNotificationsEffect(): void {
    effect((onCleanup) => {
      const currentQuery = this.notificationsQuery();
      this.notificationsReload();
      const session = this.authSession.session();
      const canReadNotifications =
        session.roles.includes('SCHOOL_ADMIN') ||
        session.roles.includes('DIRECTION') ||
        session.roles.includes('TEACHER') ||
        session.roles.includes('ACCOUNTING');

      const gatingState =
        this.resolveBasePaginatedGatingState<CommunicationNotificationRecord>(
          'Notifications load after browser hydration.',
          'Notifications require a signed-in school session.',
          'Notifications require a tenant-scoped session.',
        );

      if (gatingState) {
        this.notificationsState.set(gatingState);
        return;
      }

      if (!canReadNotifications) {
        this.notificationsState.set(
          createIdlePaginatedState(
            'Notifications are not available for the current session.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.notificationsState().page);
      this.notificationsState.set(
        createLoadingPaginatedState(currentPage, 'Notification queue is loading.'),
      );

      const subscription = this.api.listNotifications(currentQuery).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          this.notificationsState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  'No notifications are visible for the current tenant and role.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.notificationsState.set(
            createErrorPaginatedState(
              this.notificationsState().page,
              'Notifications could not be loaded from the communication service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeConversationsEffect(): void {
    effect((onCleanup) => {
      const currentQuery = this.conversationsQuery();
      this.conversationsReload();
      const session = this.authSession.session();
      const canReadConversations =
        session.roles.includes('SCHOOL_ADMIN') || session.roles.includes('TEACHER');

      const gatingState =
        this.resolveBasePaginatedGatingState<CommunicationConversationRecord>(
          'Conversations load after browser hydration.',
          'Conversations require a signed-in school session.',
          'Conversations require a tenant-scoped session.',
        );

      if (gatingState) {
        this.conversationsState.set(gatingState);
        return;
      }

      if (!canReadConversations) {
        this.conversationsState.set(
          createIdlePaginatedState(
            'Conversation history is available to SCHOOL_ADMIN and TEACHER roles only.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.conversationsState().page);
      this.conversationsState.set(
        createLoadingPaginatedState(currentPage, 'Conversation queue is loading.'),
      );

      const subscription = this.api.listConversations(currentQuery).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          const selectedConversation = pageResult.content.find(
            (candidate) => candidate.id === this.selectedConversationId(),
          );

          if (selectedConversation) {
            this.selectedConversationSnapshot.set(selectedConversation);
          }

          this.conversationsState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  'No conversations are visible for the current role.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.conversationsState.set(
            createErrorPaginatedState(
              this.conversationsState().page,
              'Conversations could not be loaded from the communication service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeMessagesEffect(): void {
    effect((onCleanup) => {
      const conversationId = this.selectedConversationId();
      const page = this.messagesPage();
      this.messagesReload();
      const session = this.authSession.session();
      const canReadConversations =
        session.roles.includes('SCHOOL_ADMIN') || session.roles.includes('TEACHER');

      const gatingState =
        this.resolveBasePaginatedGatingState<CommunicationMessageRecord>(
          'Messages load after browser hydration.',
          'Messages require a signed-in school session.',
          'Messages require a tenant-scoped session.',
        );

      if (gatingState) {
        this.messagesState.set(gatingState);
        return;
      }

      if (!canReadConversations) {
        this.messagesState.set(
          createIdlePaginatedState(
            'Messages are available to SCHOOL_ADMIN and TEACHER roles only.',
          ),
        );
        return;
      }

      if (!conversationId) {
        this.messagesState.set(
          createIdlePaginatedState('Select one conversation to inspect its message thread.'),
        );
        return;
      }

      const currentPage = untracked(() => this.messagesState().page);
      this.messagesState.set(
        createLoadingPaginatedState(currentPage, 'Conversation messages are loading.'),
      );

      const subscription = this.api
        .listMessages(conversationId, page, DEFAULT_COMMUNICATION_MESSAGES_PAGE_SIZE)
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.messagesState.set(
              pageResult.isEmpty
                ? createEmptyPaginatedState(
                    pageResult,
                    'No messages have been posted in this conversation yet.',
                  )
                : createReadyPaginatedState(pageResult),
            );
          },
          error: (error) => {
            this.messagesState.set(
              createErrorPaginatedState(
                this.messagesState().page,
                'Conversation messages could not be loaded from the communication service.',
                error,
              ),
            );
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private patchNotification(
    notification: CommunicationNotificationRecord,
  ): void {
    this.notificationsState.update((currentState) => ({
      ...currentState,
      page: currentState.page
        ? {
            ...currentState.page,
            content: currentState.page.content.map((candidate) =>
              candidate.id === notification.id ? notification : candidate,
            ),
          }
        : currentState.page,
    }));
  }

  private patchAllVisibleOwnNotificationsRead(readAt: string): void {
    const actorId = this.vm().actorId;

    this.notificationsState.update((currentState) => ({
      ...currentState,
      page: currentState.page
        ? {
            ...currentState.page,
            content: currentState.page.content.map((notification) =>
              actorId &&
              notification.recipientId === actorId &&
              notification.readAt === null
                ? {
                    ...notification,
                    readAt,
                  }
                : notification,
            ),
          }
        : currentState.page,
    }));
  }

  private resolveBasePaginatedGatingState<T>(
    browserMessage: string,
    sessionMessage: string,
    tenantMessage: string,
  ): PaginatedResourceState<T> | null {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();

    if (!this.browser) {
      return createIdlePaginatedState(browserMessage);
    }

    if (session.status !== 'ready' || !session.isAuthenticated) {
      return createIdlePaginatedState(sessionMessage);
    }

    if (!tenantId) {
      return createIdlePaginatedState(tenantMessage);
    }

    return null;
  }
}

function createIdlePaginatedState<T>(message = ''): PaginatedResourceState<T> {
  return {
    status: 'idle',
    page: null,
    message,
  };
}

function createLoadingPaginatedState<T>(
  page: ApiPageResult<T> | null,
  message: string,
): PaginatedResourceState<T> {
  return {
    status: 'loading',
    page,
    message,
  };
}

function createReadyPaginatedState<T>(
  page: ApiPageResult<T>,
): PaginatedResourceState<T> {
  return {
    status: 'ready',
    page,
    message: '',
  };
}

function createEmptyPaginatedState<T>(
  page: ApiPageResult<T> | null,
  message: string,
): PaginatedResourceState<T> {
  return {
    status: 'empty',
    page,
    message,
  };
}

function createErrorPaginatedState<T>(
  page: ApiPageResult<T> | null,
  fallbackMessage: string,
  error: unknown,
): PaginatedResourceState<T> {
  return {
    status: 'error',
    page,
    message: formatCommunicationError(error, fallbackMessage),
  };
}

function createIdleActionState(): ResourceActionState {
  return {
    status: 'idle',
    message: '',
  };
}

function createSubmittingActionState(): ResourceActionState {
  return {
    status: 'submitting',
    message: '',
  };
}

function createErrorActionState(message: string): ResourceActionState {
  return {
    status: 'error',
    message,
  };
}

function formatCommunicationError(
  error: unknown,
  fallbackMessage: string,
): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The communication gateway is currently unreachable.';
    }

    if (normalizedError.status === 403) {
      return 'The current role cannot access this communication operation.';
    }

    if (normalizedError.status === 404) {
      return 'This communication record is not available in the current tenant scope.';
    }

    if (normalizedError.validationErrors.length > 0) {
      return normalizedError.validationErrors
        .map((validationError) => validationError.message)
        .join(' ');
    }

    return normalizedError.message;
  }

  return fallbackMessage;
}
