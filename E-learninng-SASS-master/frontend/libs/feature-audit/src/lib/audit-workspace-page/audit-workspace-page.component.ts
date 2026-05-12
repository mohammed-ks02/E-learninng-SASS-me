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
import { AuditFacade } from '../audit.facade';
import { AuditDetailDrawerComponent } from '../audit-detail-drawer/audit-detail-drawer.component';
import { AuditSearchPageComponent } from '../audit-search-page/audit-search-page.component';
import { AuditTimelinePageComponent } from '../audit-timeline-page/audit-timeline-page.component';
import {
  AuditSearchQuery,
  AuditTimelineQuery,
  AuditWorkspaceView,
} from '../audit.models';
import { AUDIT_WORKSPACE_OPTIONS } from '../audit.tokens';
import {
  DEFAULT_AUDIT_SEARCH_QUERY,
  DEFAULT_AUDIT_TIMELINE_QUERY,
  compactId,
  normalizeAuditInstant,
  normalizeAuditPage,
  normalizeAuditText,
  normalizeAuditView,
} from '../audit.utils';

interface AuditRouteState {
  requestedView: AuditWorkspaceView | null;
  searchQuery: AuditSearchQuery;
  timelineQuery: AuditTimelineQuery;
  auditId: string | null;
}

@Component({
  selector: 'lib-audit-workspace-page',
  imports: [
    AuditDetailDrawerComponent,
    AuditSearchPageComponent,
    AuditTimelinePageComponent,
    SegmentedTabsComponent,
    StatCardComponent,
    StatusBadgeComponent,
  ],
  providers: [AuditFacade],
  templateUrl: './audit-workspace-page.component.html',
  styleUrl: './audit-workspace-page.component.css',
})
export class AuditWorkspacePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(AuditFacade);
  private readonly options = inject(AUDIT_WORKSPACE_OPTIONS);
  private readonly routeState = toSignal(
    this.route.queryParamMap.pipe(map((queryParamMap) => readRouteState(queryParamMap))),
    {
      initialValue: readRouteState(this.route.snapshot.queryParamMap),
    },
  );

  readonly vm = this.facade.vm;
  readonly defaultView = computed<AuditWorkspaceView>(() => 'search');
  readonly activeView = computed<AuditWorkspaceView>(
    () => this.routeState().requestedView ?? this.defaultView(),
  );
  readonly tabs = computed<readonly SegmentedTabItem[]>(() => [
    {
      id: 'search',
      label: 'Search',
      badge: countBadge(this.vm().searchState.page?.totalElements),
      description: 'Advanced filters, paginated results, and audit detail drill-down.',
      disabled: !this.vm().canReadAudit,
    },
    {
      id: 'timeline',
      label: 'Timeline',
      badge: this.vm().currentTimelineCorrelationId
        ? compactId(this.vm().currentTimelineCorrelationId)
        : 'Awaiting',
      description: 'Ordered sequence for one correlation id.',
      disabled: !this.vm().canReadAudit,
    },
  ]);
  readonly pageEyebrow = computed(() =>
    this.options.appId === 'school' ? 'school-web / audit' : 'operator-web / audit',
  );
  readonly pageTitle = computed(() =>
    this.options.appId === 'school' ? 'Audit review' : 'Cross-tenant audit review',
  );
  readonly viewSummary = computed(() => {
    if (this.activeView() === 'timeline') {
      return this.options.appId === 'school'
        ? 'Trace one tenant-scoped correlation timeline in chronological order without leaving the shared school shell.'
        : 'Inspect one cross-tenant correlation timeline while keeping the explicit tenant filter available for broader audit search.';
    }

    return this.options.appId === 'school'
      ? 'Search tenant-scoped audit rows with advanced filters, open readable before-and-after payloads, and pivot into correlation traces when needed.'
      : 'Search audit rows across tenants, apply explicit tenant filters when needed, and move from the result grid into detailed correlation timelines.';
  });
  readonly metrics = computed(() => [
    {
      label: 'Rows',
      value:
        this.activeView() === 'timeline'
          ? countBadge(this.vm().timelineState.page?.totalElements)
          : countBadge(this.vm().searchState.page?.totalElements),
      note:
        this.activeView() === 'timeline'
          ? 'Rows returned in the active correlation timeline.'
          : 'Rows returned by the current audit search filter set.',
    },
    {
      label: 'Scope',
      value: this.vm().tenantLabel,
      note: this.vm().tenantScopedByDefault
        ? 'School audit remains tenant-scoped by default.'
        : 'Operator audit can stay global or narrow to one tenant filter.',
    },
    {
      label: 'Trace',
      value: this.vm().currentTimelineCorrelationId
        ? compactId(this.vm().currentTimelineCorrelationId)
        : 'Awaiting',
      note:
        'Correlation timeline view remains available as soon as one record exposes a correlation id.',
    },
  ] as const);

  constructor() {
    effect(() => {
      this.facade.setSearchQuery(this.routeState().searchQuery);
      this.facade.setTimelineQuery(this.routeState().timelineQuery);
      this.facade.setSelectedAuditId(this.routeState().auditId);
    });
  }

  protected refresh(): void {
    this.facade.refreshSearch();

    if (this.vm().currentTimelineCorrelationId) {
      this.facade.refreshTimeline();
    }
  }

  protected async changeView(view: string): Promise<void> {
    const nextView = normalizeAuditView(view) ?? this.defaultView();
    await this.navigate(
      nextView,
      this.routeState().searchQuery,
      this.routeState().timelineQuery,
      this.routeState().auditId,
    );
  }

  protected async updateSearchQuery(query: AuditSearchQuery): Promise<void> {
    await this.navigate('search', query, this.routeState().timelineQuery, null);
  }

  protected async updateTimelineQuery(query: AuditTimelineQuery): Promise<void> {
    await this.navigate('timeline', this.routeState().searchQuery, query, null);
  }

  protected async openAudit(auditId: string): Promise<void> {
    await this.navigate(
      this.activeView(),
      this.routeState().searchQuery,
      this.routeState().timelineQuery,
      auditId,
    );
  }

  protected async closeAudit(): Promise<void> {
    await this.navigate(
      this.activeView(),
      this.routeState().searchQuery,
      this.routeState().timelineQuery,
      null,
    );
  }

  protected async openTimeline(correlationId: string): Promise<void> {
    await this.navigate(
      'timeline',
      this.routeState().searchQuery,
      {
        ...this.routeState().timelineQuery,
        correlationId,
        page: 0,
      },
      this.routeState().auditId,
    );
  }

  private navigate(
    view: AuditWorkspaceView,
    searchQuery: AuditSearchQuery,
    timelineQuery: AuditTimelineQuery,
    auditId: string | null,
  ): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: view === this.defaultView() ? null : view,
        tenantId:
          this.options.appId === 'operator' &&
          searchQuery.tenantId !== DEFAULT_AUDIT_SEARCH_QUERY.tenantId
            ? searchQuery.tenantId
            : null,
        actorId:
          searchQuery.actorId === DEFAULT_AUDIT_SEARCH_QUERY.actorId
            ? null
            : searchQuery.actorId,
        action:
          searchQuery.action === DEFAULT_AUDIT_SEARCH_QUERY.action
            ? null
            : searchQuery.action,
        entityType:
          searchQuery.entityType === DEFAULT_AUDIT_SEARCH_QUERY.entityType
            ? null
            : searchQuery.entityType,
        entityId:
          searchQuery.entityId === DEFAULT_AUDIT_SEARCH_QUERY.entityId
            ? null
            : searchQuery.entityId,
        correlationId:
          searchQuery.correlationId === DEFAULT_AUDIT_SEARCH_QUERY.correlationId
            ? null
            : searchQuery.correlationId,
        from:
          searchQuery.from === DEFAULT_AUDIT_SEARCH_QUERY.from
            ? null
            : searchQuery.from,
        to:
          searchQuery.to === DEFAULT_AUDIT_SEARCH_QUERY.to ? null : searchQuery.to,
        page:
          searchQuery.page === DEFAULT_AUDIT_SEARCH_QUERY.page
            ? null
            : searchQuery.page,
        timelineCorrelationId:
          timelineQuery.correlationId === DEFAULT_AUDIT_TIMELINE_QUERY.correlationId
            ? null
            : timelineQuery.correlationId,
        timelinePage:
          timelineQuery.page === DEFAULT_AUDIT_TIMELINE_QUERY.page
            ? null
            : timelineQuery.page,
        auditId,
      },
    });
  }
}

function readRouteState(queryParamMap: ParamMap): AuditRouteState {
  return {
    requestedView: normalizeAuditView(queryParamMap.get('view')),
    searchQuery: {
      tenantId: normalizeAuditText(queryParamMap.get('tenantId')),
      actorId: normalizeAuditText(queryParamMap.get('actorId')),
      action: normalizeAuditText(queryParamMap.get('action')),
      entityType: normalizeAuditText(queryParamMap.get('entityType')),
      entityId: normalizeAuditText(queryParamMap.get('entityId')),
      correlationId: normalizeAuditText(queryParamMap.get('correlationId')),
      from: normalizeAuditInstant(queryParamMap.get('from')),
      to: normalizeAuditInstant(queryParamMap.get('to')),
      page: normalizeAuditPage(queryParamMap.get('page')),
      size: DEFAULT_AUDIT_SEARCH_QUERY.size,
    },
    timelineQuery: {
      correlationId: normalizeAuditText(queryParamMap.get('timelineCorrelationId')),
      page: normalizeAuditPage(queryParamMap.get('timelinePage')),
      size: DEFAULT_AUDIT_TIMELINE_QUERY.size,
    },
    auditId: normalizeAuditText(queryParamMap.get('auditId')),
  };
}

function countBadge(count: number | undefined): string {
  return typeof count === 'number' ? `${count}` : 'Pending';
}
