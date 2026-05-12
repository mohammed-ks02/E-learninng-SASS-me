import { ApiPageResult } from '@frontend/shared-models';

export type CommunicationWorkspaceView = 'notifications' | 'conversations';

export interface CommunicationNotificationRecord {
  id: string;
  tenantId: string;
  recipientId: string;
  type: string;
  title: string;
  body: string | null;
  entityType: string | null;
  entityId: string | null;
  readAt: string | null;
  createdAt: string;
}

export interface CommunicationConversationRecord {
  id: string;
  tenantId: string;
  parentId: string;
  teacherId: string;
  studentId: string;
  subject: string | null;
  lastMessageAt: string | null;
  createdAt: string;
}

export interface CommunicationMessageRecord {
  id: string;
  tenantId: string;
  conversationId: string;
  senderId: string;
  senderRole: string;
  body: string;
  mediaId: string | null;
  readAt: string | null;
  createdAt: string;
}

export interface CreateCommunicationConversationPayload {
  teacherId: string;
  parentId: string;
  studentId: string;
  subject: string | null;
}

export interface CreateCommunicationMessagePayload {
  body: string;
  mediaId: string | null;
}

export interface CommunicationNotificationsQuery {
  page: number;
  size: number;
}

export interface CommunicationConversationsQuery {
  page: number;
  size: number;
}

export type ResourceStateStatus =
  | 'idle'
  | 'loading'
  | 'ready'
  | 'empty'
  | 'error';

export interface PaginatedResourceState<T> {
  status: ResourceStateStatus;
  page: ApiPageResult<T> | null;
  message: string;
}

export interface ResourceActionState {
  status: 'idle' | 'submitting' | 'error';
  message: string;
}

export interface CommunicationVm {
  tenantLabel: string;
  roleLabel: string;
  actorLabel: string;
  actorId: string | null;
  lastUpdatedLabel: string;
  notificationsQuery: CommunicationNotificationsQuery;
  conversationsQuery: CommunicationConversationsQuery;
  selectedConversationId: string | null;
  selectedConversation: CommunicationConversationRecord | null;
  messagesPage: number;
  notificationsState: PaginatedResourceState<CommunicationNotificationRecord>;
  conversationsState: PaginatedResourceState<CommunicationConversationRecord>;
  messagesState: PaginatedResourceState<CommunicationMessageRecord>;
  notificationActionState: ResourceActionState;
  createConversationState: ResourceActionState;
  createMessageState: ResourceActionState;
  actionNotice: string;
  hasSchoolAdminRole: boolean;
  hasDirectionRole: boolean;
  hasTeacherRole: boolean;
  hasAccountingRole: boolean;
  showsTenantWideNotifications: boolean;
  canReadNotifications: boolean;
  canReadConversations: boolean;
  canCreateConversations: boolean;
  canSendMessages: boolean;
}
