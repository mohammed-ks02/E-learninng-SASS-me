import { Component, inject, output, signal } from '@angular/core';
import {
  DrawerPanelComponent,
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { CommunicationFacade } from '../communication.facade';
import {
  CommunicationConversationRecord,
  CreateCommunicationConversationPayload,
} from '../communication.models';
import { CommunicationConversationDetailPageComponent } from '../communication-conversation-detail-page/communication-conversation-detail-page.component';
import { CreateConversationFormComponent } from '../create-conversation-form/create-conversation-form.component';
import {
  compactId,
  conversationLabel,
  formatDateTime,
} from '../communication.utils';

@Component({
  selector: 'lib-communication-conversations-page',
  imports: [
    CommunicationConversationDetailPageComponent,
    CreateConversationFormComponent,
    DrawerPanelComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './communication-conversations-page.component.html',
  styleUrl: './communication-conversations-page.component.css',
})
export class CommunicationConversationsPageComponent {
  private readonly facade = inject(CommunicationFacade);

  readonly conversationSelected = output<string | null>();
  protected readonly createDrawerOpen = signal(false);
  readonly vm = this.facade.vm;
  protected readonly compactId = compactId;

  protected requestPage(page: number): void {
    this.facade.setConversationsQuery({
      ...this.vm().conversationsQuery,
      page,
    });
  }

  protected openConversation(conversation: CommunicationConversationRecord): void {
    this.facade.selectConversation(conversation);
    this.conversationSelected.emit(conversation.id);
  }

  protected clearConversation(): void {
    this.conversationSelected.emit(null);
  }

  protected openCreateDrawer(): void {
    if (!this.vm().canCreateConversations) {
      return;
    }

    this.facade.resetActionState('createConversation');
    this.createDrawerOpen.set(true);
  }

  protected closeCreateDrawer(): void {
    this.facade.resetActionState('createConversation');
    this.createDrawerOpen.set(false);
  }

  protected async createConversation(
    payload: CreateCommunicationConversationPayload,
  ): Promise<void> {
    const conversation = await this.facade.createConversation(payload);

    if (conversation) {
      this.closeCreateDrawer();
      this.conversationSelected.emit(conversation.id);
    }
  }

  protected noticeTitle(): string {
    switch (this.vm().conversationsState.status) {
      case 'loading':
        return this.vm().conversationsState.page?.content?.length
          ? 'Refreshing conversations'
          : 'Loading conversations';
      case 'idle':
        return 'Conversation access required';
      case 'empty':
        return 'No conversations found';
      case 'error':
        return 'Conversation queue unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().conversationsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected conversationTitle(
    conversation: CommunicationConversationRecord,
  ): string {
    return conversationLabel(conversation);
  }

  protected lastMessageLabel(
    conversation: CommunicationConversationRecord,
  ): string {
    return formatDateTime(conversation.lastMessageAt ?? conversation.createdAt);
  }
}
