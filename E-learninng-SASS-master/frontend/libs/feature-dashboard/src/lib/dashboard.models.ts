import { StatusBadgeTone } from '@frontend/ui';

export type DashboardWidgetStatus = 'loading' | 'ready' | 'empty' | 'error';

export interface DashboardMetricCard {
  label: string;
  value: string;
  note: string;
}

export interface DashboardActivityItem {
  id: string;
  title: string;
  subtitle: string;
  meta: string;
  badge?: string;
  tone?: StatusBadgeTone;
  routePath?: string;
}

export interface DashboardListWidgetData {
  summary: string;
  items: readonly DashboardActivityItem[];
  footnote?: string;
}

export interface DashboardAttendanceItem {
  id: string;
  title: string;
  schedule: string;
  meta: string;
  badge: string;
  tone: StatusBadgeTone;
  routePath?: string;
}

export interface DashboardAttendanceWidgetData {
  summary: string;
  sessionsCountLabel: string;
  coverageLabel: string;
  items: readonly DashboardAttendanceItem[];
}

export interface DashboardWidgetState<T> {
  status: DashboardWidgetStatus;
  data: T | null;
  message: string;
}

export interface SchoolDashboardVm {
  tenantLabel: string;
  periodLabel: string;
  lastUpdatedLabel: string;
  metrics: readonly DashboardMetricCard[];
  showAdmissions: boolean;
  showAttendance: boolean;
  showPayments: boolean;
  showNotifications: boolean;
  admissions: DashboardWidgetState<DashboardListWidgetData>;
  attendance: DashboardWidgetState<DashboardAttendanceWidgetData>;
  payments: DashboardWidgetState<DashboardListWidgetData>;
  notifications: DashboardWidgetState<DashboardListWidgetData>;
  operations: DashboardWidgetState<DashboardListWidgetData>;
}
