import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import {
  CommunicationConversationRecord,
  CommunicationConversationsQuery,
  CommunicationMessageRecord,
  CommunicationNotificationRecord,
  CommunicationNotificationsQuery,
  CreateCommunicationConversationPayload,
  CreateCommunicationMessagePayload,
} from './communication.models';

@Injectable({
  providedIn: 'root',
})
export class CommunicationApiService {
  private readonly apiClient = inject(ApiClientService);

  listNotifications(query: CommunicationNotificationsQuery) {
    return this.apiClient.getPage<CommunicationNotificationRecord>(
      'comm',
      'notifications',
      {
        page: query.page,
        size: query.size,
      },
    );
  }

  markNotificationRead(notificationId: string) {
    return this.apiClient.patch<CommunicationNotificationRecord, null>(
      'comm',
      `notifications/${notificationId}/read`,
      null,
    );
  }

  markAllNotificationsRead() {
    return this.apiClient.patch<number, null>(
      'comm',
      'notifications/read-all',
      null,
    );
  }

  listConversations(query: CommunicationConversationsQuery) {
    return this.apiClient.getPage<CommunicationConversationRecord>(
      'comm',
      'conversations',
      {
        page: query.page,
        size: query.size,
      },
    );
  }

  createConversation(payload: CreateCommunicationConversationPayload) {
    return this.apiClient.post<
      CommunicationConversationRecord,
      CreateCommunicationConversationPayload
    >('comm', 'conversations', payload);
  }

  listMessages(conversationId: string, page: number, size: number) {
    return this.apiClient.getPage<CommunicationMessageRecord>(
      'comm',
      `conversations/${conversationId}/messages`,
      {
        page,
        size,
      },
    );
  }

  createMessage(
    conversationId: string,
    payload: CreateCommunicationMessagePayload,
  ) {
    return this.apiClient.post<
      CommunicationMessageRecord,
      CreateCommunicationMessagePayload
    >('comm', `conversations/${conversationId}/messages`, payload);
  }
}
