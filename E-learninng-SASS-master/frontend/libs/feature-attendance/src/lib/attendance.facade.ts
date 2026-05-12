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
import { AttendanceApiService } from './attendance.api.service';
import {
  AttendanceRecordEntry,
  AttendanceSessionRecord,
  AttendanceSessionsQuery,
  AttendanceVm,
  BulkAttendancePayload,
  CreateAttendanceSessionPayload,
  PaginatedResourceState,
  ResourceActionState,
  ResourceState,
  StudentAttendanceSummaryRecord,
} from './attendance.models';
import {
  DEFAULT_ATTENDANCE_QUERY,
  canTeacherManageSession,
  compactId,
  sameAttendanceQuery,
} from './attendance.utils';

const SESSION_RECORDS_PAGE_SIZE = 20;
const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class AttendanceFacade {
  private readonly api = inject(AttendanceApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly query = signal<AttendanceSessionsQuery>(
    DEFAULT_ATTENDANCE_QUERY,
  );
  private readonly selectedSessionId = signal<string | null>(null);
  private readonly selectedSessionSnapshot =
    signal<AttendanceSessionRecord | null>(null);
  private readonly selectedStudentId = signal<string | null>(null);
  private readonly sessionRecordsPage = signal(0);

  private readonly sessionsReload = signal(0);
  private readonly recordsReload = signal(0);
  private readonly summaryReload = signal(0);
  private readonly lastUpdatedAt = signal<Date | null>(null);
  private readonly actionNotice = signal('');

  private readonly sessionsState = signal<
    PaginatedResourceState<AttendanceSessionRecord>
  >(
    createIdlePaginatedState(
      'Attendance sessions load after the browser session resolves the tenant context.',
    ),
  );
  private readonly sessionRecordsState = signal<
    PaginatedResourceState<AttendanceRecordEntry>
  >(
    createIdlePaginatedState(
      'Select an attendance session to review or edit its records.',
    ),
  );
  private readonly studentSummaryState = signal<
    ResourceState<StudentAttendanceSummaryRecord>
  >(
    createIdleResourceState(
      'Choose one student to review the recent attendance summary.',
    ),
  );

  private readonly createState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly markState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly closeState = signal<ResourceActionState>(
    createIdleActionState(),
  );

  readonly vm = computed<AttendanceVm>(() => {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();
    const selectedSession =
      this.sessionsState()
        .page?.content.find((candidate) => candidate.id === this.selectedSessionId()) ??
      this.selectedSessionSnapshot();
    const hasTeacherRole = session.roles.includes('TEACHER');
    const hasAdminReadRole =
      session.roles.includes('SCHOOL_ADMIN') || session.roles.includes('DIRECTION');
    const canManageSelectedSession = canTeacherManageSession(
      selectedSession,
      session.actorId,
      hasTeacherRole,
    );

    return {
      tenantLabel: tenantId ? `Tenant ${compactId(tenantId)}` : 'Tenant pending',
      readinessLabel: this.browser
        ? tenantId
          ? 'Live SIS attendance'
          : 'Tenant context required'
        : 'Awaiting browser hydration',
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first sync'
          : 'Loads after browser hydration',
      roleLabel: session.roles.length > 0 ? session.roles.join(', ') : 'No active role',
      actorLabel: session.actorId ? compactId(session.actorId) : 'Actor pending',
      actorId: session.actorId,
      query: this.query(),
      selectedSessionId: this.selectedSessionId(),
      selectedSession,
      selectedStudentId: this.selectedStudentId(),
      sessionsState: this.sessionsState(),
      sessionRecordsState: this.sessionRecordsState(),
      studentSummaryState: this.studentSummaryState(),
      createState: this.createState(),
      markState: this.markState(),
      closeState: this.closeState(),
      actionNotice: this.actionNotice(),
      hasTeacherRole,
      canCreateSession: hasTeacherRole,
      canManageSelectedSession,
      canMarkSession:
        canManageSelectedSession && selectedSession?.status === 'OPEN',
      canCloseSession:
        canManageSelectedSession && selectedSession?.status === 'OPEN',
      canReadSummary: hasTeacherRole || hasAdminReadRole,
    };
  });

  constructor() {
    this.initializeSessionsEffect();
    this.initializeSessionRecordsEffect();
    this.initializeStudentSummaryEffect();
  }

  setQuery(nextQuery: AttendanceSessionsQuery): void {
    if (sameAttendanceQuery(this.query(), nextQuery)) {
      return;
    }

    this.query.set(nextQuery);
  }

  setSessionId(sessionId: string | null): void {
    const normalizedSessionId = normalizeId(sessionId);

    if (normalizedSessionId === this.selectedSessionId()) {
      return;
    }

    this.selectedSessionId.set(normalizedSessionId);
    this.sessionRecordsPage.set(0);
    this.actionNotice.set('');
    this.resetActionState('mark');
    this.resetActionState('close');

    if (!normalizedSessionId) {
      this.selectedSessionSnapshot.set(null);
      return;
    }

    if (this.selectedSessionSnapshot()?.id !== normalizedSessionId) {
      this.selectedSessionSnapshot.set(null);
    }
  }

  selectSession(session: AttendanceSessionRecord | null): void {
    this.selectedSessionSnapshot.set(session);
    this.setSessionId(session?.id ?? null);
  }

  setStudentId(studentId: string | null): void {
    const normalizedStudentId = normalizeId(studentId);

    if (normalizedStudentId === this.selectedStudentId()) {
      return;
    }

    this.selectedStudentId.set(normalizedStudentId);
  }

  setSessionRecordsPage(page: number): void {
    this.sessionRecordsPage.set(Math.max(0, Math.trunc(page)));
  }

  refreshSessions(): void {
    this.sessionsReload.update((value) => value + 1);
  }

  refreshSelectedContext(): void {
    this.recordsReload.update((value) => value + 1);

    if (this.selectedStudentId()) {
      this.summaryReload.update((value) => value + 1);
    }
  }

  resetActionState(action: 'create' | 'mark' | 'close'): void {
    switch (action) {
      case 'create':
        this.createState.set(createIdleActionState());
        return;
      case 'mark':
        this.markState.set(createIdleActionState());
        return;
      case 'close':
        this.closeState.set(createIdleActionState());
        return;
    }
  }

  async createSession(
    payload: CreateAttendanceSessionPayload,
  ): Promise<AttendanceSessionRecord | null> {
    if (!this.vm().canCreateSession) {
      this.createState.set(
        createErrorActionState('Only teachers can create attendance sessions.'),
      );
      return null;
    }

    this.actionNotice.set('');
    this.createState.set(createSubmittingActionState());

    try {
      const session = await firstValueFrom(this.api.createSession(payload));

      this.createState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.selectedSessionSnapshot.set(session);
      this.selectedSessionId.set(session.id);
      this.sessionRecordsPage.set(0);
      this.actionNotice.set('Attendance session created and ready for marking.');
      this.sessionsReload.update((value) => value + 1);
      return session;
    } catch (error) {
      this.createState.set(
        createErrorActionState(
          formatAttendanceError(error, 'Attendance session creation failed.'),
        ),
      );
      return null;
    }
  }

  async bulkMarkAttendance(payload: BulkAttendancePayload): Promise<boolean> {
    const selectedSession = this.vm().selectedSession;

    if (!selectedSession) {
      this.markState.set(
        createErrorActionState('Choose an attendance session before saving marks.'),
      );
      return false;
    }

    if (!this.vm().canMarkSession) {
      this.markState.set(
        createErrorActionState(
          'Only the owning teacher can bulk mark an open attendance session.',
        ),
      );
      return false;
    }

    this.actionNotice.set('');
    this.markState.set(createSubmittingActionState());

    try {
      const savedRecords = await firstValueFrom(
        this.api.bulkMarkAttendance(selectedSession.id, payload),
      );

      this.markState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set(
        `Saved ${savedRecords.length} attendance record${savedRecords.length === 1 ? '' : 's'}.`,
      );
      this.recordsReload.update((value) => value + 1);
      this.sessionsReload.update((value) => value + 1);

      if (
        this.selectedStudentId() &&
        payload.records.some((record) => record.studentId === this.selectedStudentId())
      ) {
        this.summaryReload.update((value) => value + 1);
      }

      return true;
    } catch (error) {
      this.markState.set(
        createErrorActionState(
          formatAttendanceError(error, 'Bulk attendance save failed.'),
        ),
      );
      return false;
    }
  }

  async closeSession(): Promise<boolean> {
    const selectedSession = this.vm().selectedSession;

    if (!selectedSession) {
      this.closeState.set(
        createErrorActionState('Choose an attendance session before closing it.'),
      );
      return false;
    }

    if (!this.vm().canCloseSession) {
      this.closeState.set(
        createErrorActionState(
          'Only the owning teacher can close an open attendance session.',
        ),
      );
      return false;
    }

    this.actionNotice.set('');
    this.closeState.set(createSubmittingActionState());

    try {
      const session = await firstValueFrom(this.api.closeSession(selectedSession.id));

      this.closeState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.selectedSessionSnapshot.set(session);
      this.actionNotice.set('Attendance session closed.');
      this.sessionsReload.update((value) => value + 1);
      this.recordsReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.closeState.set(
        createErrorActionState(
          formatAttendanceError(error, 'Attendance session close failed.'),
        ),
      );
      return false;
    }
  }

  private initializeSessionsEffect(): void {
    effect((onCleanup) => {
      const currentQuery = this.query();
      this.sessionsReload();

      const gatingState =
        this.resolveBasePaginatedGatingState<AttendanceSessionRecord>(
          'Attendance sessions load after browser hydration.',
          'Attendance sessions require a signed-in school session.',
          'Attendance sessions require a tenant-scoped session.',
        );

      if (gatingState) {
        this.sessionsState.set(gatingState);
        return;
      }

      const currentPage = untracked(() => this.sessionsState().page);
      this.sessionsState.set(
        createLoadingPaginatedState(currentPage, 'Attendance sessions are loading.'),
      );

      const subscription = this.api.listSessions(currentQuery).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          this.sessionsState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  'No attendance sessions match the current filter.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.sessionsState.set(
            createErrorPaginatedState(
              this.sessionsState().page,
              'Attendance sessions could not be loaded from SIS.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeSessionRecordsEffect(): void {
    effect((onCleanup) => {
      const sessionId = this.selectedSessionId();
      const page = this.sessionRecordsPage();
      this.recordsReload();

      const gatingState =
        this.resolveBasePaginatedGatingState<AttendanceRecordEntry>(
          'Attendance records load after browser hydration.',
          'Attendance records require a signed-in school session.',
          'Attendance records require a tenant-scoped session.',
        );

      if (gatingState) {
        this.sessionRecordsState.set(gatingState);
        return;
      }

      if (!sessionId) {
        this.sessionRecordsState.set(
          createIdlePaginatedState(
            'Select an attendance session to review or edit its records.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.sessionRecordsState().page);
      this.sessionRecordsState.set(
        createLoadingPaginatedState(
          currentPage,
          'Attendance records are loading.',
        ),
      );

      const subscription = this.api
        .listSessionRecords(sessionId, page, SESSION_RECORDS_PAGE_SIZE)
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.sessionRecordsState.set(
              pageResult.isEmpty
                ? createEmptyPaginatedState(
                    pageResult,
                    'No attendance records have been saved for this session yet.',
                  )
                : createReadyPaginatedState(pageResult),
            );
          },
          error: (error) => {
            this.sessionRecordsState.set(
              createErrorPaginatedState(
                this.sessionRecordsState().page,
                'Attendance records could not be loaded from SIS.',
                error,
              ),
            );
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeStudentSummaryEffect(): void {
    effect((onCleanup) => {
      const studentId = this.selectedStudentId();
      this.summaryReload();

      const gatingState =
        this.resolveBaseResourceGatingState<StudentAttendanceSummaryRecord>(
          'Student summaries load after browser hydration.',
          'Student summaries require a signed-in school session.',
          'Student summaries require a tenant-scoped session.',
        );

      if (gatingState) {
        this.studentSummaryState.set(gatingState);
        return;
      }

      if (!studentId) {
        this.studentSummaryState.set(
          createIdleResourceState(
            'Choose one student to review the recent attendance summary.',
          ),
        );
        return;
      }

      const currentData = untracked(() => this.studentSummaryState().data);
      this.studentSummaryState.set(
        createLoadingResourceState(
          currentData,
          'Student attendance summary is loading.',
        ),
      );

      const subscription = this.api.getStudentSummary(studentId).subscribe({
        next: (summary) => {
          this.lastUpdatedAt.set(new Date());
          this.studentSummaryState.set(createReadyResourceState(summary));
        },
        error: (error) => {
          this.studentSummaryState.set(
            createErrorResourceState(
              this.studentSummaryState().data,
              'Student attendance summary could not be loaded from SIS.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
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

  private resolveBaseResourceGatingState<T>(
    browserMessage: string,
    sessionMessage: string,
    tenantMessage: string,
  ): ResourceState<T> | null {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();

    if (!this.browser) {
      return createIdleResourceState(browserMessage);
    }

    if (session.status !== 'ready' || !session.isAuthenticated) {
      return createIdleResourceState(sessionMessage);
    }

    if (!tenantId) {
      return createIdleResourceState(tenantMessage);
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
  page: ApiPageResult<T>,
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
    message: formatAttendanceError(error, fallbackMessage),
  };
}

function createIdleResourceState<T>(message = ''): ResourceState<T> {
  return {
    status: 'idle',
    data: null,
    message,
  };
}

function createLoadingResourceState<T>(
  data: T | null,
  message: string,
): ResourceState<T> {
  return {
    status: 'loading',
    data,
    message,
  };
}

function createReadyResourceState<T>(data: T): ResourceState<T> {
  return {
    status: 'ready',
    data,
    message: '',
  };
}

function createErrorResourceState<T>(
  data: T | null,
  fallbackMessage: string,
  error: unknown,
): ResourceState<T> {
  return {
    status: 'error',
    data,
    message: formatAttendanceError(error, fallbackMessage),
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

function normalizeId(value: string | null | undefined): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

function formatAttendanceError(
  error: unknown,
  fallbackMessage: string,
): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The SIS gateway is currently unreachable.';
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
