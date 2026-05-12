import { Component, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import {
  SegmentedTabItem,
  SegmentedTabsComponent,
  StatCardComponent,
  StatusBadgeComponent,
} from '@frontend/ui';
import { map } from 'rxjs';
import { CommunicationFacade } from '../communication.facade';
import { CommunicationWorkspaceView } from '../communication.models';
import { CommunicationConversationsPageComponent } from '../communication-conversations-page/communication-conversations-page.component';
import { CommunicationNotificationsPageComponent } from '../communication-notifications-page/communication-notifications-page.component';
import {
  compactId,
  normalizeCommunicationId,
  normalizeCommunicationView,
  visibleUnreadCount,
} from '../communication.utils';

interface CommunicationRouteState {
  requestedView: CommunicationWorkspaceView | null;
  conversationId: string | null;
}

@Component({
  selector: 'lib-communication-workspace-page',
  imports: [
    CommunicationConversationsPageComponent,
    CommunicationNotificationsPageComponent,
    SegmentedTabsComponent,
    StatCardComponent,
    StatusBadgeComponent,
  ],
  providers: [CommunicationFacade],
  templateUrl: './communication-workspace-page.component.html',
  styleUrl: './communication-workspace-page.component.css',
})
export class CommunicationWorkspacePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(CommunicationFacade);
  private readonly routeState = toSignal(
    this.route.queryParamMap.pipe(map((queryParamMap) => readRouteState(queryParamMap))),
    {
      initialValue: readRouteState(this.route.snapshot.queryParamMap),
    },
  );

  readonly vm = this.facade.vm;
  readonly defaultView = computed<CommunicationWorkspaceView>(() => 'notifications');
  readonly activeView = computed<CommunicationWorkspaceView>(() => {
    const requestedView = this.routeState().requestedView;

    if (!requestedView) {
      return this.defaultView();
    }

    if (requestedView === 'conversations' && !this.vm().canReadConversations) {
      return 'notifications';
    }

    return requestedView;
  });
  readonly tabs = computed<readonly SegmentedTabItem[]>(() => [
    {
      id: 'notifications',
      label: 'Notifications',
      badge: countBadge(this.vm().notificationsState.page?.totalElements),
      description: 'Tenant notification queue and read-state actions.',
      disabled: !this.vm().canReadNotifications,
    },
    {
      id: 'conversations',
      label: 'Conversations',
      badge: countBadge(this.vm().conversationsState.page?.totalElements),
      description: 'Teacher-admin review workspace for parent-teacher threads.',
      disabled: !this.vm().canReadConversations,
    },
  ]);
  readonly viewSummary = computed(() => {
    if (this.activeView() === 'notifications') {
      return 'Review paginated school notifications, handle read-state updates, and keep full-page notification logic separate from lightweight shell widgets.';
    }

    return 'Inspect paginated conversations in a desktop split-view layout, with teacher-only compose actions and school-admin read access kept distinct.';
  });
  readonly metrics = computed(() => [
    {
      label: 'Notifications',
      value: countBadge(this.vm().notificationsState.page?.totalElements),
      note: 'Visible notification rows returned for the current tenant and role.',
    },
    {
      label: 'Visible unread',
      value: `${visibleUnreadCount(this.vm().notificationsState.page?.content ?? [])}`,
      note: 'Unread items in the currently loaded notification page.',
    },
    {
      label: 'Focus',
      value:
        this.activeView() === 'conversations' && this.vm().selectedConversationId
          ? compactId(this.vm().selectedConversationId)
          : this.activeView() === 'conversations'
            ? 'Queue'
            : 'Notifications',
      note:
        this.activeView() === 'conversations'
          ? 'Conversation detail stays alongside the queue in a split-view layout.'
          : 'Notification review and unread handling remain isolated from message threads.',
    },
  ] as const);

  constructor() {
    effect(() => {
      this.facade.setConversationId(
        this.activeView() === 'conversations' ? this.routeState().conversationId : null,
      );
    });
  }

  protected refresh(): void {
    this.facade.refreshNotifications();

    if (this.vm().canReadConversations) {
      this.facade.refreshConversations();
    }

    if (this.vm().selectedConversationId) {
      this.facade.refreshCurrentConversation();
    }
  }

  protected async changeView(view: string): Promise<void> {
    const nextView = normalizeCommunicationView(view) ?? this.defaultView();
    await this.navigate(nextView, null);
  }

  protected async selectConversation(
    conversationId: string | null,
  ): Promise<void> {
    await this.navigate('conversations', conversationId);
  }

  private navigate(
    view: CommunicationWorkspaceView,
    conversationId: string | null,
  ): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: view === this.defaultView() ? null : view,
        conversationId,
      },
    });
  }
}

function readRouteState(queryParamMap: ParamMap): CommunicationRouteState {
  return {
    requestedView: normalizeCommunicationView(queryParamMap.get('view')),
    conversationId: normalizeCommunicationId(queryParamMap.get('conversationId')),
  };
}

function countBadge(count: number | undefined): string {
  return typeof count === 'number' ? `${count}` : 'Pending';
}
