import { StatusBadgeTone } from '@frontend/ui';
import {
  ATTENDANCE_RECORD_STATUSES,
  ATTENDANCE_SESSION_STATUSES,
  AttendanceRecordStatus,
  AttendanceSessionRecord,
  AttendanceSessionStatus,
  AttendanceSessionsQuery,
  AttendanceWorkspaceView,
} from './attendance.models';

export interface AttendanceStatusOption {
  value: AttendanceRecordStatus;
  label: string;
}

export const DEFAULT_ATTENDANCE_QUERY: AttendanceSessionsQuery = {
  classGroupId: null,
  sessionDate: null,
  page: 0,
  size: 10,
};

export const ATTENDANCE_STATUS_OPTIONS: readonly AttendanceStatusOption[] = [
  { value: 'PRESENT', label: 'Present' },
  { value: 'ABSENT', label: 'Absent' },
  { value: 'LATE', label: 'Late' },
  { value: 'EXCUSED', label: 'Excused' },
] as const;

export const ATTENDANCE_VIEWS: readonly AttendanceWorkspaceView[] = [
  'sessions',
  'create',
  'mark',
  'records',
  'summary',
] as const;

export function normalizeAttendanceView(
  value: string | null | undefined,
): AttendanceWorkspaceView {
  return ATTENDANCE_VIEWS.includes(value as AttendanceWorkspaceView)
    ? (value as AttendanceWorkspaceView)
    : 'sessions';
}

export function normalizeAttendanceQueryText(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizeAttendanceDate(
  value: string | null | undefined,
): string | null {
  if (typeof value !== 'string' || !value.trim()) {
    return null;
  }

  return /^\d{4}-\d{2}-\d{2}$/.test(value.trim()) ? value.trim() : null;
}

export function sameAttendanceQuery(
  left: AttendanceSessionsQuery,
  right: AttendanceSessionsQuery,
): boolean {
  return (
    left.classGroupId === right.classGroupId &&
    left.sessionDate === right.sessionDate &&
    left.page === right.page &&
    left.size === right.size
  );
}

export function compactId(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  return value.length <= 10
    ? value
    : `${value.slice(0, 6)}...${value.slice(-4)}`;
}

export function formatDate(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? new Intl.DateTimeFormat('en-US', {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
      }).format(parsedDate)
    : value ?? 'Unknown';
}

export function formatDateTime(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? new Intl.DateTimeFormat('en-US', {
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      }).format(parsedDate)
    : value ?? 'Unavailable';
}

export function formatTime(value: string | null | undefined): string {
  if (!value) {
    return 'Unscheduled';
  }

  const parts = value.split(':');

  if (parts.length < 2) {
    return value;
  }

  const hour = Number.parseInt(parts[0] ?? '', 10);
  const minute = Number.parseInt(parts[1] ?? '', 10);

  if (!Number.isFinite(hour) || !Number.isFinite(minute)) {
    return value;
  }

  const date = new Date();
  date.setHours(hour, minute, 0, 0);

  return new Intl.DateTimeFormat('en-US', {
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
}

export function sessionTimeRange(session: AttendanceSessionRecord): string {
  if (!session.startTime && !session.endTime) {
    return 'No time window captured';
  }

  if (session.startTime && session.endTime) {
    return `${formatTime(session.startTime)} to ${formatTime(session.endTime)}`;
  }

  return session.startTime
    ? `Starts ${formatTime(session.startTime)}`
    : `Ends ${formatTime(session.endTime)}`;
}

export function sessionStatusLabel(status: AttendanceSessionStatus): string {
  return status === 'OPEN' ? 'Open' : 'Closed';
}

export function sessionStatusTone(
  status: AttendanceSessionStatus,
): StatusBadgeTone {
  return status === 'OPEN' ? 'accent' : 'neutral';
}

export function attendanceStatusLabel(status: AttendanceRecordStatus): string {
  return status.toLowerCase().replace(/^\w/, (value) => value.toUpperCase());
}

export function attendanceStatusTone(
  status: AttendanceRecordStatus,
): StatusBadgeTone {
  switch (status) {
    case 'PRESENT':
      return 'success';
    case 'ABSENT':
      return 'danger';
    case 'LATE':
      return 'warning';
    case 'EXCUSED':
      return 'accent';
  }
}

export function canTeacherManageSession(
  session: AttendanceSessionRecord | null,
  actorId: string | null,
  hasTeacherRole: boolean,
): boolean {
  return !!session && hasTeacherRole && !!actorId && session.teacherId === actorId;
}

export function isAttendanceSessionStatus(
  value: string,
): value is AttendanceSessionStatus {
  return (ATTENDANCE_SESSION_STATUSES as readonly string[]).includes(value);
}

export function isAttendanceRecordStatus(
  value: string,
): value is AttendanceRecordStatus {
  return (ATTENDANCE_RECORD_STATUSES as readonly string[]).includes(value);
}
