import { Component, computed, inject, output } from '@angular/core';
import {
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { CommunicationFacade } from '../communication.facade';
import { CreateCommunicationMessagePayload } from '../communication.models';
import { CreateMessageFormComponent } from '../create-message-form/create-message-form.component';
import {
  compactId,
  conversationLabel,
  formatDateTime,
  humanizeEnum,
  sortMessagesForDisplay,
} from '../communication.utils';

@Component({
  selector: 'lib-communication-conversation-detail-page',
  imports: [
    CreateMessageFormComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './communication-conversation-detail-page.component.html',
  styleUrl: './communication-conversation-detail-page.component.css',
})
export class CommunicationConversationDetailPageComponent {
  private readonly facade = inject(CommunicationFacade);

  readonly closeRequested = output<void>();
  readonly vm = this.facade.vm;
  protected readonly compactId = compactId;
  protected readonly selectedConversation = computed(() => this.vm().selectedConversation);
  protected readonly messageItems = computed(() =>
    sortMessagesForDisplay(this.vm().messagesState.page?.content ?? []),
  );
  protected readonly conversationTitle = computed(() =>
    conversationLabel(this.selectedConversation()),
  );

  protected close(): void {
    this.closeRequested.emit();
  }

  protected requestMessagesPage(page: number): void {
    this.facade.setMessagesPage(page);
  }

  protected async sendMessage(
    payload: CreateCommunicationMessagePayload,
  ): Promise<void> {
    await this.facade.createMessage(payload);
  }

  protected noticeTitle(): string {
    switch (this.vm().messagesState.status) {
      case 'loading':
        return this.vm().messagesState.page?.content?.length
          ? 'Refreshing messages'
          : 'Loading messages';
      case 'idle':
        return 'Conversation selection required';
      case 'empty':
        return 'No messages yet';
      case 'error':
        return 'Messages unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().messagesState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected senderTone(senderRole: string): 'accent' | 'neutral' | 'warning' {
    switch (senderRole) {
      case 'TEACHER':
        return 'accent';
      case 'PARENT':
        return 'warning';
      default:
        return 'neutral';
    }
  }

  protected senderLabel(senderRole: string): string {
    return humanizeEnum(senderRole);
  }

  protected createdAtLabel(value: string | null | undefined): string {
    return formatDateTime(value);
  }
}
