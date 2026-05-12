import {
  CommunicationConversationRecord,
  CommunicationConversationsQuery,
  CommunicationMessageRecord,
  CommunicationNotificationRecord,
  CommunicationNotificationsQuery,
  CommunicationWorkspaceView,
} from './communication.models';

export const DEFAULT_COMMUNICATION_NOTIFICATIONS_QUERY: CommunicationNotificationsQuery =
  {
    page: 0,
    size: 10,
  };

export const DEFAULT_COMMUNICATION_CONVERSATIONS_QUERY: CommunicationConversationsQuery =
  {
    page: 0,
    size: 10,
  };

export const DEFAULT_COMMUNICATION_MESSAGES_PAGE_SIZE = 10;

const DATE_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  year: 'numeric',
});
const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

export function sameNotificationsQuery(
  left: CommunicationNotificationsQuery,
  right: CommunicationNotificationsQuery,
): boolean {
  return left.page === right.page && left.size === right.size;
}

export function sameConversationsQuery(
  left: CommunicationConversationsQuery,
  right: CommunicationConversationsQuery,
): boolean {
  return left.page === right.page && left.size === right.size;
}

export function normalizeCommunicationView(
  value: string | null | undefined,
): CommunicationWorkspaceView | null {
  return value === 'notifications' || value === 'conversations' ? value : null;
}

export function normalizeCommunicationId(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizeCommunicationText(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizePageNumber(value: string | null | undefined): number {
  const numericValue = Number(value);

  return Number.isInteger(numericValue) && numericValue >= 0 ? numericValue : 0;
}

export function compactId(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  return value.length <= 10 ? value : `${value.slice(0, 6)}...${value.slice(-4)}`;
}

export function humanizeEnum(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  const normalized = value.toLowerCase().replace(/_/g, ' ');

  return normalized.charAt(0).toUpperCase() + normalized.slice(1);
}

export function formatDate(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? DATE_FORMATTER.format(parsedDate)
    : 'Date unavailable';
}

export function formatDateTime(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? DATETIME_FORMATTER.format(parsedDate)
    : 'Time unavailable';
}

export function isUnreadNotification(
  notification: CommunicationNotificationRecord,
): boolean {
  return notification.readAt === null;
}

export function canMarkNotificationRead(
  notification: CommunicationNotificationRecord,
  actorId: string | null,
): boolean {
  return Boolean(
    actorId &&
      notification.recipientId === actorId &&
      isUnreadNotification(notification),
  );
}

export function notificationReadTone(
  notification: CommunicationNotificationRecord,
): 'warning' | 'neutral' {
  return isUnreadNotification(notification) ? 'warning' : 'neutral';
}

export function visibleUnreadCount(
  notifications: readonly CommunicationNotificationRecord[],
): number {
  return notifications.filter((notification) => isUnreadNotification(notification))
    .length;
}

export function visibleOwnUnreadCount(
  notifications: readonly CommunicationNotificationRecord[],
  actorId: string | null,
): number {
  return notifications.filter((notification) =>
    canMarkNotificationRead(notification, actorId),
  ).length;
}

export function canTeacherSendToConversation(
  conversation: CommunicationConversationRecord | null | undefined,
  actorId: string | null,
): boolean {
  return Boolean(conversation && actorId && conversation.teacherId === actorId);
}

export function sortMessagesForDisplay(
  messages: readonly CommunicationMessageRecord[],
): readonly CommunicationMessageRecord[] {
  return [...messages].reverse();
}

export function conversationLabel(
  conversation: CommunicationConversationRecord | null | undefined,
): string {
  if (!conversation) {
    return 'Conversation';
  }

  return conversation.subject?.trim() || `Student ${compactId(conversation.studentId)}`;
}
