import { isPlatformBrowser } from '@angular/common';
import {
  PLATFORM_ID,
  effect,
  inject,
  Injectable,
  signal,
} from '@angular/core';
import {
  ApiRequestError,
  ApiClientService,
  mapUnknownError,
} from '@frontend/api-client';
import {
  AuthSessionFacade,
  TenantContextService,
  hasAnyRole,
} from '@frontend/auth';
import { PlatformRole } from '@frontend/shared-models';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import {
  DashboardActivityItem,
  DashboardAttendanceItem,
  DashboardAttendanceWidgetData,
  DashboardListWidgetData,
  DashboardMetricCard,
  DashboardWidgetState,
  SchoolDashboardVm,
} from './dashboard.models';

interface AdmissionRecord {
  id: string;
  academicYearId: string;
  levelId: string;
  studentFirstName: string;
  studentLastName: string;
  status: string;
  submittedAt: string;
  reviewedAt: string | null;
}

interface AttendanceSessionRecord {
  id: string;
  classGroupId: string;
  subjectId: string;
  teacherId: string;
  sessionDate: string;
  startTime: string | null;
  endTime: string | null;
  status: string;
}

interface NotificationRecord {
  id: string;
  type: string;
  title: string;
  body: string;
  readAt: string | null;
  createdAt: string;
}

interface InvoiceRecord {
  id: string;
  outstandingAmount: number | string;
  currency: string;
}

interface PaymentRecord {
  id: string;
  invoiceId: string;
  amount: number | string;
  currency: string;
  method: string;
  reference: string | null;
  paidAt: string;
  receiptMediaId: string | null;
}

interface CollectionsReportResponse {
  content: readonly PaymentRecord[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  from: string;
  to: string;
  totalsByCurrency: Record<string, number | string>;
}

interface AdmissionsResult {
  total: number;
  widget: DashboardWidgetState<DashboardListWidgetData>;
}

interface AttendanceResult {
  total: number;
  openCount: number;
  widget: DashboardWidgetState<DashboardAttendanceWidgetData>;
}

interface FinanceResult {
  unpaidTotal: number;
  collectionsLabel: string;
  widget: DashboardWidgetState<DashboardListWidgetData>;
}

interface NotificationsResult {
  total: number;
  unreadVisible: number;
  widget: DashboardWidgetState<DashboardListWidgetData>;
}

const ADMISSIONS_ROLES: readonly PlatformRole[] = ['SCHOOL_ADMIN', 'DIRECTION'];
const ATTENDANCE_ROLES: readonly PlatformRole[] = [
  'SCHOOL_ADMIN',
  'DIRECTION',
  'TEACHER',
];
const FINANCE_ROLES: readonly PlatformRole[] = ['DIRECTION', 'ACCOUNTING'];
const INTEGER_FORMATTER = new Intl.NumberFormat('en-US', {
  maximumFractionDigits: 0,
});
const DATE_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
});
const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});
const TIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class SchoolDashboardFacade {
  private readonly apiClient = inject(ApiClientService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly reloadToken = signal(0);
  private readonly state = signal<SchoolDashboardVm>(
    createInitialDashboardVm(null, false),
  );

  readonly vm = this.state.asReadonly();

  constructor() {
    effect((onCleanup) => {
        this.reloadToken();

        const session = this.authSession.session();
        const tenantId = this.tenantContext.tenantId();
        const browser = isPlatformBrowser(this.platformId);

        this.state.set(createInitialDashboardVm(tenantId, browser));

        if (!browser || session.status !== 'ready' || !session.isAuthenticated) {
          return;
        }

        if (!tenantId) {
          this.state.set(createTenantPendingDashboardVm());
          return;
        }

        const subscription = this.fetchDashboardVm(tenantId, session.roles).subscribe(
          (dashboardVm) => this.state.set(dashboardVm),
        );

        onCleanup(() => subscription.unsubscribe());
      });
  }

  reload(): void {
    this.reloadToken.update((value) => value + 1);
  }

  private fetchDashboardVm(
    tenantId: string,
    roles: readonly PlatformRole[],
  ): Observable<SchoolDashboardVm> {
    const showAdmissions = hasAnyRole(roles, ADMISSIONS_ROLES);
    const showAttendance = hasAnyRole(roles, ATTENDANCE_ROLES);
    const showPayments = hasAnyRole(roles, FINANCE_ROLES);

    return forkJoin({
      admissions: showAdmissions
        ? this.loadAdmissions()
        : of(createHiddenAdmissionsResult()),
      attendance: showAttendance
        ? this.loadAttendance()
        : of(createHiddenAttendanceResult()),
      finance: showPayments ? this.loadFinance() : of(createHiddenFinanceResult()),
      notifications: this.loadNotifications(),
    }).pipe(
      map(({ admissions, attendance, finance, notifications }) => ({
        tenantLabel: `Tenant ${compactId(tenantId)}`,
        periodLabel: monthWindowLabel(),
        lastUpdatedLabel: `Updated ${DATETIME_FORMATTER.format(new Date())}`,
        metrics: createMetrics(
          tenantId,
          admissions.total,
          attendance.total,
          finance.unpaidTotal,
          finance.collectionsLabel,
          notifications.total,
        ),
        showAdmissions,
        showAttendance,
        showPayments,
        showNotifications: true,
        admissions: admissions.widget,
        attendance: attendance.widget,
        payments: finance.widget,
        notifications: notifications.widget,
        operations: createOperationsWidget(
          showAdmissions,
          showAttendance,
          showPayments,
          admissions,
          attendance,
          finance,
          notifications,
        ),
      })),
      catchError((error) =>
        of(
          createFatalDashboardVm(
            tenantId,
            showAdmissions,
            showAttendance,
            showPayments,
            error,
          ),
        ),
      ),
    );
  }

  private loadAdmissions(): Observable<AdmissionsResult> {
    return this.apiClient
      .getPage<AdmissionRecord>('sis', 'admissions', {
        page: 0,
        size: 5,
        sort: {
          field: 'submittedAt',
          direction: 'desc',
        },
      })
      .pipe(
        map((page) =>
          page.isEmpty
            ? {
                total: page.totalElements,
                widget: createEmptyWidgetState<DashboardListWidgetData>(
                  'No admissions have reached this tenant yet.',
                ),
              }
            : {
                total: page.totalElements,
                widget: createReadyWidgetState({
                  summary: `${page.totalElements} admission ${pluralize('record', page.totalElements)} currently tracked in SIS.`,
                  items: page.content.map((admission) =>
                    mapAdmissionItem(admission),
                  ),
                  footnote:
                    'Latest submissions and reviews from the admission workflow.',
                }),
              },
        ),
        catchError((error) =>
          of({
            total: 0,
            widget: createErrorWidgetState<DashboardListWidgetData>(
              'Admissions are unavailable right now.',
              error,
            ),
          }),
        ),
      );
  }

  private loadAttendance(): Observable<AttendanceResult> {
    const today = formatDateForApi(new Date());

    return this.apiClient
      .getPage<AttendanceSessionRecord>(
        'sis',
        'attendance/sessions',
        {
          page: 0,
          size: 5,
        },
        {
          params: {
            date: today,
          },
        },
      )
      .pipe(
        map((page) => {
          const openCount = page.content.filter(
            (session) => session.status === 'OPEN',
          ).length;

          return page.isEmpty
            ? {
                total: page.totalElements,
                openCount,
                widget: createEmptyWidgetState<DashboardAttendanceWidgetData>(
                  'No attendance sessions are recorded for today yet.',
                ),
              }
            : {
                total: page.totalElements,
                openCount,
                widget: createReadyWidgetState({
                  summary: `${page.totalElements} ${pluralize('session', page.totalElements)} scheduled for ${DATE_FORMATTER.format(new Date())}.`,
                  sessionsCountLabel: `${page.totalElements} today`,
                  coverageLabel:
                    openCount > 0
                      ? `${openCount} still open`
                      : 'Latest sessions are closed',
                  items: page.content.map((session) =>
                    mapAttendanceItem(session),
                  ),
                }),
              };
        }),
        catchError((error) =>
          of({
            total: 0,
            openCount: 0,
            widget: createErrorWidgetState<DashboardAttendanceWidgetData>(
              'Attendance coverage is unavailable right now.',
              error,
            ),
          }),
        ),
      );
  }

  private loadFinance(): Observable<FinanceResult> {
    const from = startOfMonth(new Date());
    const to = new Date();

    return forkJoin({
      unpaid: this.apiClient.getPage<InvoiceRecord>('finance', 'reports/unpaid', {
        page: 0,
        size: 1,
      }),
      collections: this.apiClient.get<CollectionsReportResponse>(
        'finance',
        'reports/collections',
        {
          params: {
            from: from.toISOString(),
            to: to.toISOString(),
            page: 0,
            size: 5,
          },
        },
      ),
    }).pipe(
      map(({ unpaid, collections }) => {
        const collectionsLabel = summarizeCurrencyTotals(collections.totalsByCurrency);

        return collections.content.length
          ? {
              unpaidTotal: unpaid.totalElements,
              collectionsLabel,
              widget: createReadyWidgetState({
                summary: `${collectionsLabel} collected this month with ${unpaid.totalElements} outstanding ${pluralize('invoice', unpaid.totalElements)} still open.`,
                items: collections.content.map((payment) => mapPaymentItem(payment)),
                footnote: `Collections window ${DATE_FORMATTER.format(from)} to ${DATE_FORMATTER.format(to)}.`,
              }),
            }
          : {
              unpaidTotal: unpaid.totalElements,
              collectionsLabel,
              widget: createEmptyWidgetState<DashboardListWidgetData>(
                `No payments have been captured since ${DATE_FORMATTER.format(from)}.`,
              ),
            };
      }),
      catchError((error) =>
        of({
          unpaidTotal: 0,
          collectionsLabel: 'Unavailable',
          widget: createErrorWidgetState<DashboardListWidgetData>(
            'Finance summaries are unavailable right now.',
            error,
          ),
        }),
      ),
    );
  }

  private loadNotifications(): Observable<NotificationsResult> {
    return this.apiClient
      .getPage<NotificationRecord>('comm', 'notifications', {
        page: 0,
        size: 6,
      })
      .pipe(
        map((page) => {
          const unreadVisible = page.content.filter(
            (notification) => notification.readAt === null,
          ).length;

          return page.isEmpty
            ? {
                total: page.totalElements,
                unreadVisible,
                widget: createEmptyWidgetState<DashboardListWidgetData>(
                  'No notifications are waiting for this session.',
                ),
              }
            : {
                total: page.totalElements,
                unreadVisible,
                widget: createReadyWidgetState({
                  summary: `${page.totalElements} visible ${pluralize('notification', page.totalElements)} across the current school session.`,
                  items: page.content.map((notification) =>
                    mapNotificationItem(notification),
                  ),
                  footnote:
                    unreadVisible > 0
                      ? `${unreadVisible} unread ${pluralize('item', unreadVisible)} in the latest feed.`
                      : 'Latest notifications are already marked as read.',
                }),
              };
        }),
        catchError((error) =>
          of({
            total: 0,
            unreadVisible: 0,
            widget: createErrorWidgetState<DashboardListWidgetData>(
              'Notifications are unavailable right now.',
              error,
            ),
          }),
        ),
      );
  }
}

function createInitialDashboardVm(
  tenantId: string | null,
  browser: boolean,
): SchoolDashboardVm {
  const loadingMessage = browser
    ? 'Live widgets are connecting to school services.'
    : 'Live widgets start loading after the browser session hydrates.';

  return {
    tenantLabel: tenantId ? `Tenant ${compactId(tenantId)}` : 'Tenant pending',
    periodLabel: monthWindowLabel(),
    lastUpdatedLabel: browser ? 'Refreshing live data' : 'Awaiting browser session',
    metrics: [
      {
        label: 'Tenant',
        value: tenantId ? compactId(tenantId) : 'Pending',
        note: 'School dashboards remain scoped to the active tenant context.',
      },
      {
        label: 'Live data',
        value: browser ? 'Loading' : 'Browser',
        note: loadingMessage,
      },
    ],
    showAdmissions: true,
    showAttendance: true,
    showPayments: true,
    showNotifications: true,
    admissions: createLoadingWidgetState<DashboardListWidgetData>(loadingMessage),
    attendance:
      createLoadingWidgetState<DashboardAttendanceWidgetData>(loadingMessage),
    payments: createLoadingWidgetState<DashboardListWidgetData>(loadingMessage),
    notifications:
      createLoadingWidgetState<DashboardListWidgetData>(loadingMessage),
    operations: createLoadingWidgetState<DashboardListWidgetData>(loadingMessage),
  };
}

function createTenantPendingDashboardVm(): SchoolDashboardVm {
  const message =
    'A tenant-scoped session is required before school KPIs and activity feeds can load.';

  return {
    tenantLabel: 'Tenant pending',
    periodLabel: monthWindowLabel(),
    lastUpdatedLabel: 'Tenant context missing',
    metrics: [
      {
        label: 'Tenant',
        value: 'Required',
        note: 'School-web only loads live data once a tenant context is resolved.',
      },
    ],
    showAdmissions: true,
    showAttendance: true,
    showPayments: true,
    showNotifications: true,
    admissions: createErrorWidgetState<DashboardListWidgetData>(message, null),
    attendance: createErrorWidgetState<DashboardAttendanceWidgetData>(
      message,
      null,
    ),
    payments: createErrorWidgetState<DashboardListWidgetData>(message, null),
    notifications: createErrorWidgetState<DashboardListWidgetData>(
      message,
      null,
    ),
    operations: createErrorWidgetState<DashboardListWidgetData>(message, null),
  };
}

function createFatalDashboardVm(
  tenantId: string,
  showAdmissions: boolean,
  showAttendance: boolean,
  showPayments: boolean,
  error: unknown,
): SchoolDashboardVm {
  const message = formatWidgetError(
    error,
    'Dashboard refresh failed before the widgets could settle.',
  );

  return {
    tenantLabel: `Tenant ${compactId(tenantId)}`,
    periodLabel: monthWindowLabel(),
    lastUpdatedLabel: 'Refresh failed',
    metrics: [
      {
        label: 'Tenant',
        value: compactId(tenantId),
        note: 'The dashboard kept the tenant scope but live refresh failed.',
      },
    ],
    showAdmissions,
    showAttendance,
    showPayments,
    showNotifications: true,
    admissions: createErrorWidgetState<DashboardListWidgetData>(message, error),
    attendance: createErrorWidgetState<DashboardAttendanceWidgetData>(
      message,
      error,
    ),
    payments: createErrorWidgetState<DashboardListWidgetData>(message, error),
    notifications: createErrorWidgetState<DashboardListWidgetData>(
      message,
      error,
    ),
    operations: createErrorWidgetState<DashboardListWidgetData>(message, error),
  };
}

function createHiddenAdmissionsResult(): AdmissionsResult {
  return {
    total: 0,
    widget: createEmptyWidgetState<DashboardListWidgetData>(
      'Admissions are hidden for the current role.',
    ),
  };
}

function createHiddenAttendanceResult(): AttendanceResult {
  return {
    total: 0,
    openCount: 0,
    widget: createEmptyWidgetState<DashboardAttendanceWidgetData>(
      'Attendance is hidden for the current role.',
    ),
  };
}

function createHiddenFinanceResult(): FinanceResult {
  return {
    unpaidTotal: 0,
    collectionsLabel: 'Hidden',
    widget: createEmptyWidgetState<DashboardListWidgetData>(
      'Finance widgets are hidden for the current role.',
    ),
  };
}

function createMetrics(
  tenantId: string,
  admissionsTotal: number,
  attendanceTotal: number,
  unpaidTotal: number,
  collectionsLabel: string,
  notificationsTotal: number,
): readonly DashboardMetricCard[] {
  const metrics: DashboardMetricCard[] = [
    {
      label: 'Tenant',
      value: compactId(tenantId),
      note: 'Active school scope for this browser session.',
    },
    {
      label: 'Notifications',
      value: INTEGER_FORMATTER.format(notificationsTotal),
      note: 'Visible communication and workflow alerts in the feed.',
    },
  ];

  if (admissionsTotal > 0) {
    metrics.push({
      label: 'Admissions',
      value: INTEGER_FORMATTER.format(admissionsTotal),
      note: 'Current admission records visible to school leadership.',
    });
  }

  if (attendanceTotal > 0) {
    metrics.push({
      label: 'Sessions today',
      value: INTEGER_FORMATTER.format(attendanceTotal),
      note: 'Attendance sessions already captured for today.',
    });
  }

  if (collectionsLabel !== 'Hidden') {
    metrics.push({
      label: 'Collections',
      value: collectionsLabel,
      note: `Outstanding invoices: ${INTEGER_FORMATTER.format(unpaidTotal)}`,
    });
  }

  return metrics;
}

function createOperationsWidget(
  showAdmissions: boolean,
  showAttendance: boolean,
  showPayments: boolean,
  admissions: AdmissionsResult,
  attendance: AttendanceResult,
  finance: FinanceResult,
  notifications: NotificationsResult,
): DashboardWidgetState<DashboardListWidgetData> {
  const items: DashboardActivityItem[] = [];

  if (showAdmissions) {
    items.push({
      id: 'ops-admissions',
      title: 'Admissions review',
      subtitle:
        admissions.widget.status === 'error'
          ? admissions.widget.message
          : `${INTEGER_FORMATTER.format(admissions.total)} ${pluralize('record', admissions.total)} currently in the admission workflow.`,
      meta: 'Keep intake screening moving from the admissions route.',
      badge: admissions.widget.status === 'error' ? 'Blocked' : 'SIS',
      tone: admissions.widget.status === 'error' ? 'danger' : 'accent',
      routePath: 'admissions',
    });
  }

  if (showAttendance) {
    items.push({
      id: 'ops-attendance',
      title: 'Attendance coverage',
      subtitle:
        attendance.widget.status === 'error'
          ? attendance.widget.message
          : `${INTEGER_FORMATTER.format(attendance.total)} ${pluralize('session', attendance.total)} tracked today, ${INTEGER_FORMATTER.format(attendance.openCount)} still open.`,
      meta: 'Validate class coverage and session closure from attendance.',
      badge: attendance.widget.status === 'error' ? 'Blocked' : 'SIS',
      tone: attendance.widget.status === 'error' ? 'danger' : 'warning',
      routePath: 'attendance',
    });
  }

  if (showPayments) {
    items.push({
      id: 'ops-finance',
      title: 'Collections & arrears',
      subtitle:
        finance.widget.status === 'error'
          ? finance.widget.message
          : `${finance.collectionsLabel} collected with ${INTEGER_FORMATTER.format(finance.unpaidTotal)} unpaid ${pluralize('invoice', finance.unpaidTotal)} remaining.`,
      meta: 'Follow collections and outstanding invoices from finance.',
      badge: finance.widget.status === 'error' ? 'Blocked' : 'Finance',
      tone: finance.widget.status === 'error' ? 'danger' : 'success',
      routePath: 'finance',
    });
  }

  items.push({
    id: 'ops-communication',
    title: 'Communication watch',
    subtitle:
      notifications.widget.status === 'error'
        ? notifications.widget.message
        : `${INTEGER_FORMATTER.format(notifications.unreadVisible)} unread ${pluralize('item', notifications.unreadVisible)} in the latest notification feed.`,
    meta: 'Use communication routes to clear alerts and follow operational signals.',
    badge: notifications.widget.status === 'error' ? 'Blocked' : 'Comm',
    tone: notifications.widget.status === 'error' ? 'danger' : 'accent',
    routePath: 'communication',
  });

  return createReadyWidgetState({
    summary:
      'Operational sections consolidate the next route handoffs without relying on a single aggregate endpoint.',
    items,
    footnote:
      'Each item reuses live widget outputs so one service failure does not blank the whole dashboard.',
  });
}

function createLoadingWidgetState<T>(message: string): DashboardWidgetState<T> {
  return {
    status: 'loading',
    data: null,
    message,
  };
}

function createReadyWidgetState<T>(data: T): DashboardWidgetState<T> {
  return {
    status: 'ready',
    data,
    message: '',
  };
}

function createEmptyWidgetState<T>(message: string): DashboardWidgetState<T> {
  return {
    status: 'empty',
    data: null,
    message,
  };
}

function createErrorWidgetState<T>(
  fallbackMessage: string,
  error: unknown,
): DashboardWidgetState<T> {
  return {
    status: 'error',
    data: null,
    message: error ? formatWidgetError(error, fallbackMessage) : fallbackMessage,
  };
}

function mapAdmissionItem(admission: AdmissionRecord): DashboardActivityItem {
  return {
    id: admission.id,
    title: `${admission.studentFirstName} ${admission.studentLastName}`.trim(),
    subtitle: `Submitted ${formatDateTime(admission.submittedAt)}`,
    meta: `Status ${humanizeEnum(admission.status)} - Level ${compactId(admission.levelId)}`,
    badge: humanizeEnum(admission.status),
    tone: toneForAdmissionStatus(admission.status),
    routePath: 'admissions',
  };
}

function mapAttendanceItem(
  session: AttendanceSessionRecord,
): DashboardAttendanceItem {
  return {
    id: session.id,
    title: `Class ${compactId(session.classGroupId)}`,
    schedule: buildSessionSchedule(
      session.sessionDate,
      session.startTime,
      session.endTime,
    ),
    meta: `Subject ${compactId(session.subjectId)} - Teacher ${compactId(session.teacherId)}`,
    badge: humanizeEnum(session.status),
    tone: session.status === 'OPEN' ? 'warning' : 'success',
    routePath: 'attendance',
  };
}

function mapPaymentItem(payment: PaymentRecord): DashboardActivityItem {
  return {
    id: payment.id,
    title: formatCurrency(payment.amount, payment.currency),
    subtitle: `Invoice ${compactId(payment.invoiceId)} - ${humanizeEnum(payment.method)}`,
    meta:
      payment.reference && payment.reference.trim()
        ? `${payment.reference.trim()} - ${formatDateTime(payment.paidAt)}`
        : formatDateTime(payment.paidAt),
    badge: payment.receiptMediaId ? 'Receipt ready' : 'Receipt queued',
    tone: payment.receiptMediaId ? 'success' : 'accent',
    routePath: 'finance',
  };
}

function mapNotificationItem(
  notification: NotificationRecord,
): DashboardActivityItem {
  return {
    id: notification.id,
    title: notification.title,
    subtitle: notification.body,
    meta: `${humanizeEnum(notification.type)} - ${formatDateTime(notification.createdAt)}`,
    badge: notification.readAt ? 'Read' : 'Unread',
    tone: notification.readAt ? 'neutral' : 'warning',
    routePath: 'communication',
  };
}

function toneForAdmissionStatus(status: string) {
  switch (status) {
    case 'APPROVED':
      return 'success';
    case 'REJECTED':
      return 'danger';
    case 'UNDER_REVIEW':
      return 'accent';
    default:
      return 'warning';
  }
}

function buildSessionSchedule(
  sessionDate: string,
  startTime: string | null,
  endTime: string | null,
): string {
  const date = parseIsoDate(sessionDate);
  const dateLabel = date ? DATE_FORMATTER.format(date) : sessionDate;
  const startLabel = startTime ? formatTimeValue(startTime) : 'TBD';
  const endLabel = endTime ? formatTimeValue(endTime) : 'TBD';

  return `${dateLabel} - ${startLabel} to ${endLabel}`;
}

function formatTimeValue(value: string): string {
  const timeDate = new Date(`2000-01-01T${value}`);

  return Number.isNaN(timeDate.getTime()) ? value : TIME_FORMATTER.format(timeDate);
}

function formatWidgetError(error: unknown, fallbackMessage: string): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The gateway or service is currently unreachable.';
    }

    if (normalizedError.status === 404) {
      return 'This backend endpoint is not available in the current environment.';
    }

    if (normalizedError.status === 403) {
      return 'The current role cannot load this widget from the backend.';
    }

    return normalizedError.message;
  }

  return fallbackMessage;
}

function monthWindowLabel(): string {
  const from = startOfMonth(new Date());
  const to = new Date();

  return `${DATE_FORMATTER.format(from)} to ${DATE_FORMATTER.format(to)}`;
}

function startOfMonth(reference: Date): Date {
  return new Date(reference.getFullYear(), reference.getMonth(), 1);
}

function formatDateForApi(reference: Date): string {
  const year = reference.getFullYear();
  const month = `${reference.getMonth() + 1}`.padStart(2, '0');
  const day = `${reference.getDate()}`.padStart(2, '0');

  return `${year}-${month}-${day}`;
}

function formatDateTime(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? DATETIME_FORMATTER.format(parsedDate)
    : 'Time unavailable';
}

function formatCurrency(amount: number | string, currency: string): string {
  const numericAmount = typeof amount === 'number' ? amount : Number(amount);

  if (!Number.isFinite(numericAmount)) {
    return currency;
  }

  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency,
    maximumFractionDigits: 2,
  }).format(numericAmount);
}

function summarizeCurrencyTotals(
  totalsByCurrency: Record<string, number | string>,
): string {
  const entries = Object.entries(totalsByCurrency);

  if (!entries.length) {
    return 'No collections';
  }

  if (entries.length === 1) {
    const [currency, amount] = entries[0];

    return formatCurrency(amount, currency);
  }

  return `${entries.length} currencies`;
}

function humanizeEnum(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  const normalized = value.toLowerCase().replace(/_/g, ' ');

  return normalized.charAt(0).toUpperCase() + normalized.slice(1);
}

function compactId(value: string | null | undefined): string {
  if (!value || value.length <= 10) {
    return value ?? 'Unknown';
  }

  return `${value.slice(0, 6)}...${value.slice(-4)}`;
}

function parseIsoDate(value: string): Date | null {
  const parsedDate = new Date(value);

  return Number.isNaN(parsedDate.getTime()) ? null : parsedDate;
}

function pluralize(label: string, count: number): string {
  return count === 1 ? label : `${label}s`;
}
