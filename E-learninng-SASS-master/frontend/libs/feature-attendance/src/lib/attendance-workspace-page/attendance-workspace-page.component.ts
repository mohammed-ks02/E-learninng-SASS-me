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
import { AttendanceCreateSessionPageComponent } from '../attendance-create-session-page/attendance-create-session-page.component';
import { AttendanceFacade } from '../attendance.facade';
import { AttendanceMarkingPageComponent } from '../attendance-marking-page/attendance-marking-page.component';
import {
  AttendanceSessionRecord,
  AttendanceSessionsQuery,
} from '../attendance.models';
import { AttendanceSessionListPageComponent } from '../attendance-session-list-page/attendance-session-list-page.component';
import {
  DEFAULT_ATTENDANCE_QUERY,
  compactId,
  normalizeAttendanceDate,
  normalizeAttendanceQueryText,
  normalizeAttendanceView,
} from '../attendance.utils';

type AttendanceRouteView = 'sessions' | 'create' | 'mark';

interface AttendanceRouteState {
  requestedView: AttendanceRouteView;
  query: AttendanceSessionsQuery;
  sessionId: string | null;
  studentId: string | null;
}

@Component({
  selector: 'lib-attendance-workspace-page',
  imports: [
    AttendanceCreateSessionPageComponent,
    AttendanceMarkingPageComponent,
    AttendanceSessionListPageComponent,
    SegmentedTabsComponent,
    StatCardComponent,
    StatusBadgeComponent,
  ],
  providers: [AttendanceFacade],
  templateUrl: './attendance-workspace-page.component.html',
})
export class AttendanceWorkspacePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(AttendanceFacade);
  private readonly routeState = toSignal(
    this.route.queryParamMap.pipe(map((queryParamMap) => readRouteState(queryParamMap))),
    {
      initialValue: readRouteState(this.route.snapshot.queryParamMap),
    },
  );

  readonly vm = this.facade.vm;
  readonly activeView = computed<AttendanceRouteView>(() => {
    const requestedView = this.routeState().requestedView;

    if (requestedView === 'create' && !this.vm().canCreateSession) {
      return 'sessions';
    }

    if (requestedView === 'mark' && !this.routeState().sessionId) {
      return 'sessions';
    }

    return requestedView;
  });
  readonly tabs = computed<readonly SegmentedTabItem[]>(() => [
    {
      id: 'sessions',
      label: 'Sessions',
      badge: countBadge(this.vm().sessionsState.page?.totalElements),
      description: 'Teacher-owned session history and admin-readable attendance trace.',
    },
    {
      id: 'create',
      label: 'Create',
      badge: this.vm().canCreateSession ? 'Ready' : 'Hidden',
      description: 'Open one new attendance session before bulk marking.',
      disabled: !this.vm().canCreateSession,
    },
    {
      id: 'mark',
      label: 'Session detail',
      badge: this.vm().selectedSessionId ? compactId(this.vm().selectedSessionId) : 'Select',
      description: 'Bulk marking, close session, and student summary review.',
      disabled: !this.vm().selectedSessionId,
    },
  ]);
  readonly viewSummary = computed(() => {
    switch (this.activeView()) {
      case 'create':
        return 'Create one attendance session against the existing SIS contract without introducing teacher-side lookup assumptions that the backend does not expose yet.';
      case 'mark':
        return 'Review one session, save bulk marks efficiently, close the session when complete, and inspect one student summary from the same workspace.';
      default:
        return 'Keep attendance sessions paginated and filterable so teachers can continue their current session and admin roles can review tenant attendance history safely.';
    }
  });
  readonly metrics = computed(() => [
    {
      label: 'Sessions',
      value: countBadge(this.vm().sessionsState.page?.totalElements),
      note: 'Tenant-scoped attendance sessions returned by the current filter.',
    },
    {
      label: 'Focus',
      value:
        this.activeView() === 'create'
          ? 'Create'
          : this.vm().selectedSessionId
            ? compactId(this.vm().selectedSessionId)
            : 'Queue',
      note:
        this.activeView() === 'mark'
          ? 'The selected session stays attached while records and summary refresh.'
          : 'Queue filters remain stable while moving between attendance views.',
    },
    {
      label: 'Summary',
      value: this.vm().selectedStudentId ? compactId(this.vm().selectedStudentId) : 'Awaiting',
      note: this.vm().selectedStudentId
        ? 'Student summary uses the selected record row from the current session.'
        : 'Open one student summary from the session detail view when needed.',
    },
  ] as const);

  constructor() {
    effect(() => {
      const routeState = this.routeState();
      this.facade.setQuery(routeState.query);
      this.facade.setSessionId(routeState.sessionId);
      this.facade.setStudentId(routeState.studentId);
    });
  }

  protected refresh(): void {
    this.facade.refreshSessions();

    if (this.vm().selectedSessionId) {
      this.facade.refreshSelectedContext();
    }
  }

  protected async changeView(view: string): Promise<void> {
    const nextView = normalizeRouteView(view);

    await this.navigate(
      nextView,
      this.vm().query,
      nextView === 'mark' ? this.routeState().sessionId : null,
      nextView === 'mark' ? this.routeState().studentId : null,
    );
  }

  protected async openCreate(): Promise<void> {
    await this.navigate('create', this.vm().query, null, null);
  }

  protected async openSessionDetail(
    session: AttendanceSessionRecord,
  ): Promise<void> {
    this.facade.selectSession(session);
    await this.navigate('mark', this.vm().query, session.id, null);
  }

  protected async handleSessionCreated(sessionId: string): Promise<void> {
    await this.navigate('mark', this.vm().query, sessionId, null);
  }

  protected async handleSummaryRequested(studentId: string): Promise<void> {
    await this.navigate('mark', this.vm().query, this.routeState().sessionId, studentId);
  }

  protected async backToSessions(): Promise<void> {
    await this.navigate('sessions', this.vm().query, null, null);
  }

  private navigate(
    view: AttendanceRouteView,
    query: AttendanceSessionsQuery,
    sessionId: string | null,
    studentId: string | null,
  ): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: view === 'sessions' ? null : view,
        classGroupId:
          query.classGroupId === DEFAULT_ATTENDANCE_QUERY.classGroupId
            ? null
            : query.classGroupId,
        sessionDate:
          query.sessionDate === DEFAULT_ATTENDANCE_QUERY.sessionDate
            ? null
            : query.sessionDate,
        page: query.page === DEFAULT_ATTENDANCE_QUERY.page ? null : query.page,
        sessionId,
        studentId,
      },
    });
  }
}

function readRouteState(queryParamMap: ParamMap): AttendanceRouteState {
  return {
    requestedView: normalizeRouteView(queryParamMap.get('view')),
    query: {
      classGroupId: normalizeAttendanceQueryText(queryParamMap.get('classGroupId')),
      sessionDate: normalizeAttendanceDate(queryParamMap.get('sessionDate')),
      page: normalizePageNumber(queryParamMap.get('page')),
      size: DEFAULT_ATTENDANCE_QUERY.size,
    },
    sessionId: normalizeAttendanceQueryText(queryParamMap.get('sessionId')),
    studentId: normalizeAttendanceQueryText(queryParamMap.get('studentId')),
  };
}

function normalizeRouteView(value: string | null | undefined): AttendanceRouteView {
  const normalizedValue = normalizeAttendanceView(value);

  return normalizedValue === 'create' || normalizedValue === 'mark'
    ? normalizedValue
    : 'sessions';
}

function normalizePageNumber(value: string | null | undefined): number {
  const parsedValue = Number.parseInt(value ?? '', 10);
  return Number.isFinite(parsedValue) && parsedValue >= 0
    ? parsedValue
    : DEFAULT_ATTENDANCE_QUERY.page;
}

function countBadge(value: number | undefined): string {
  return typeof value === 'number' ? `${value}` : 'Pending';
}
