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
import { AuditApiService } from './audit.api.service';
import {
  AuditLogRecord,
  AuditSearchQuery,
  AuditTimelineQuery,
  AuditVm,
  PaginatedResourceState,
} from './audit.models';
import { AUDIT_WORKSPACE_OPTIONS } from './audit.tokens';
import {
  DEFAULT_AUDIT_SEARCH_QUERY,
  DEFAULT_AUDIT_TIMELINE_QUERY,
  compactId,
  sameAuditSearchQuery,
  sameAuditTimelineQuery,
} from './audit.utils';

const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class AuditFacade {
  private readonly api = inject(AuditApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly options = inject(AUDIT_WORKSPACE_OPTIONS);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly searchQuery = signal<AuditSearchQuery>(
    DEFAULT_AUDIT_SEARCH_QUERY,
  );
  private readonly timelineQuery = signal<AuditTimelineQuery>(
    DEFAULT_AUDIT_TIMELINE_QUERY,
  );
  private readonly selectedAuditId = signal<string | null>(null);
  private readonly selectedAuditSnapshot = signal<AuditLogRecord | null>(null);
  private readonly searchReload = signal(0);
  private readonly timelineReload = signal(0);
  private readonly lastUpdatedAt = signal<Date | null>(null);

  private readonly searchState = signal<PaginatedResourceState<AuditLogRecord>>(
    createIdlePaginatedState(
      'Audit search loads after the browser session resolves access and scope.',
    ),
  );
  private readonly timelineState = signal<PaginatedResourceState<AuditLogRecord>>(
    createIdlePaginatedState(
      'Open one correlation timeline to inspect the ordered audit sequence.',
    ),
  );

  readonly vm = computed<AuditVm>(() => {
    const session = this.authSession.session();
    const sessionTenantId = this.tenantContext.tenantId();
    const canFilterTenant = this.options.appId === 'operator';
    const currentTenantFilter =
      this.options.appId === 'school'
        ? sessionTenantId
        : this.searchQuery().tenantId;
    const selectedAudit =
      this.searchState()
        .page?.content.find(
          (candidate) => candidate.id === this.selectedAuditId(),
        ) ??
      this.timelineState()
        .page?.content.find(
          (candidate) => candidate.id === this.selectedAuditId(),
        ) ??
      this.selectedAuditSnapshot();
    const currentTimelineCorrelationId =
      this.timelineQuery().correlationId ?? selectedAudit?.correlationId ?? null;
    const canReadAudit =
      session.roles.includes('SUPER_ADMIN') ||
      session.roles.includes('SCHOOL_ADMIN') ||
      session.roles.includes('DIRECTION');

    return {
      appId: this.options.appId,
      tenantLabel:
        this.options.appId === 'school'
          ? sessionTenantId
            ? `Tenant ${compactId(sessionTenantId)}`
            : 'Tenant pending'
          : currentTenantFilter
            ? `Tenant ${compactId(currentTenantFilter)}`
            : 'All tenants',
      roleLabel:
        session.roles.length > 0 ? session.roles.join(', ') : 'No active role',
      actorLabel: session.actorId ? compactId(session.actorId) : 'Actor pending',
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first audit sync'
          : 'Loads after browser hydration',
      searchQuery: this.searchQuery(),
      timelineQuery: this.timelineQuery(),
      currentTenantFilter,
      currentTimelineCorrelationId,
      selectedAuditId: this.selectedAuditId(),
      selectedAudit,
      searchState: this.searchState(),
      timelineState: this.timelineState(),
      canFilterTenant,
      tenantScopedByDefault: this.options.appId === 'school',
      canReadAudit,
    };
  });

  constructor() {
    this.initializeSearchEffect();
    this.initializeTimelineEffect();
  }

  setSearchQuery(nextQuery: AuditSearchQuery): void {
    if (sameAuditSearchQuery(this.searchQuery(), nextQuery)) {
      return;
    }

    this.searchQuery.set(nextQuery);
  }

  setTimelineQuery(nextQuery: AuditTimelineQuery): void {
    if (sameAuditTimelineQuery(this.timelineQuery(), nextQuery)) {
      return;
    }

    this.timelineQuery.set(nextQuery);
  }

  setSelectedAuditId(auditId: string | null): void {
    if (auditId === this.selectedAuditId()) {
      return;
    }

    this.selectedAuditId.set(auditId);

    if (!auditId) {
      this.selectedAuditSnapshot.set(null);
      return;
    }

    if (this.selectedAuditSnapshot()?.id !== auditId) {
      this.selectedAuditSnapshot.set(null);
    }
  }

  selectAudit(auditLog: AuditLogRecord | null): void {
    this.selectedAuditSnapshot.set(auditLog);
    this.setSelectedAuditId(auditLog?.id ?? null);
  }

  refreshSearch(): void {
    this.searchReload.update((value) => value + 1);
  }

  refreshTimeline(): void {
    this.timelineReload.update((value) => value + 1);
  }

  private initializeSearchEffect(): void {
    effect((onCleanup) => {
      const query = this.searchQuery();
      this.searchReload();
      const session = this.authSession.session();
      const canReadAudit =
        session.roles.includes('SUPER_ADMIN') ||
        session.roles.includes('SCHOOL_ADMIN') ||
        session.roles.includes('DIRECTION');
      const gatingState = this.resolveSearchGatingState();

      if (gatingState) {
        this.searchState.set(gatingState);
        return;
      }

      if (!canReadAudit) {
        this.searchState.set(
          createIdlePaginatedState(
            'Audit search is restricted to SUPER_ADMIN, SCHOOL_ADMIN, and DIRECTION roles.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.searchState().page);
      this.searchState.set(
        createLoadingPaginatedState(currentPage, 'Audit records are loading.'),
      );

      const subscription = this.api.search(this.effectiveSearchQuery(query)).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          const selectedAudit = pageResult.content.find(
            (candidate) => candidate.id === this.selectedAuditId(),
          );

          if (selectedAudit) {
            this.selectedAuditSnapshot.set(selectedAudit);
          }

          this.searchState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  'No audit rows matched the current filter set.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.searchState.set(
            createErrorPaginatedState(
              this.searchState().page,
              'Audit search could not be loaded from the audit service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeTimelineEffect(): void {
    effect((onCleanup) => {
      const query = this.timelineQuery();
      this.timelineReload();
      const session = this.authSession.session();
      const canReadAudit =
        session.roles.includes('SUPER_ADMIN') ||
        session.roles.includes('SCHOOL_ADMIN') ||
        session.roles.includes('DIRECTION');
      const gatingState = this.resolveTimelineGatingState(query);

      if (gatingState) {
        this.timelineState.set(gatingState);
        return;
      }

      if (!canReadAudit || !query.correlationId) {
        this.timelineState.set(
          createIdlePaginatedState(
            'Open one correlation id to inspect its ordered audit timeline.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.timelineState().page);
      this.timelineState.set(
        createLoadingPaginatedState(
          currentPage,
          'Correlation timeline is loading.',
        ),
      );

      const subscription = this.api
        .timeline(query.correlationId, query.page, query.size)
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            const selectedAudit = pageResult.content.find(
              (candidate) => candidate.id === this.selectedAuditId(),
            );

            if (selectedAudit) {
              this.selectedAuditSnapshot.set(selectedAudit);
            }

            this.timelineState.set(
              pageResult.isEmpty
                ? createEmptyPaginatedState(
                    pageResult,
                    'No audit rows were returned for this correlation id.',
                  )
                : createReadyPaginatedState(pageResult),
            );
          },
          error: (error) => {
            this.timelineState.set(
              createErrorPaginatedState(
                this.timelineState().page,
                'Correlation timeline could not be loaded from the audit service.',
                error,
              ),
            );
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private effectiveSearchQuery(query: AuditSearchQuery): AuditSearchQuery {
    return {
      ...query,
      tenantId:
        this.options.appId === 'school'
          ? this.tenantContext.tenantId()
          : query.tenantId,
    };
  }

  private resolveSearchGatingState(): PaginatedResourceState<AuditLogRecord> | null {
    const session = this.authSession.session();

    if (!this.browser) {
      return createIdlePaginatedState('Audit search loads after browser hydration.');
    }

    if (session.status !== 'ready' || !session.isAuthenticated) {
      return createIdlePaginatedState(
        'Audit search requires a signed-in backoffice session.',
      );
    }

    if (this.options.appId === 'school' && !this.tenantContext.tenantId()) {
      return createIdlePaginatedState(
        'School audit search requires a tenant-scoped session.',
      );
    }

    return null;
  }

  private resolveTimelineGatingState(
    query: AuditTimelineQuery,
  ): PaginatedResourceState<AuditLogRecord> | null {
    const session = this.authSession.session();

    if (!this.browser) {
      return createIdlePaginatedState('Audit timeline loads after browser hydration.');
    }

    if (session.status !== 'ready' || !session.isAuthenticated) {
      return createIdlePaginatedState(
        'Audit timeline requires a signed-in backoffice session.',
      );
    }

    if (this.options.appId === 'school' && !this.tenantContext.tenantId()) {
      return createIdlePaginatedState(
        'School audit timeline requires a tenant-scoped session.',
      );
    }

    if (!query.correlationId) {
      return createIdlePaginatedState(
        'Open one correlation id to inspect its ordered audit timeline.',
      );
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
    message: formatAuditError(error, fallbackMessage),
  };
}

function formatAuditError(error: unknown, fallbackMessage: string): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The audit gateway is currently unreachable.';
    }

    if (normalizedError.status === 403) {
      return 'The current session cannot access this audit operation.';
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
