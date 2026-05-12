import { ApiPageResult } from '@frontend/shared-models';

export const ATTENDANCE_SESSION_STATUSES = ['OPEN', 'CLOSED'] as const;
export const ATTENDANCE_RECORD_STATUSES = [
  'PRESENT',
  'ABSENT',
  'LATE',
  'EXCUSED',
] as const;

export type AttendanceWorkspaceView =
  | 'sessions'
  | 'create'
  | 'mark'
  | 'records'
  | 'summary';

export type AttendanceSessionStatus =
  (typeof ATTENDANCE_SESSION_STATUSES)[number];
export type AttendanceRecordStatus =
  (typeof ATTENDANCE_RECORD_STATUSES)[number];

export interface AttendanceSessionRecord {
  id: string;
  tenantId: string;
  classGroupId: string;
  subjectId: string | null;
  teacherId: string;
  sessionDate: string;
  startTime: string | null;
  endTime: string | null;
  status: AttendanceSessionStatus;
  createdAt: string;
}

export interface AttendanceRecordEntry {
  id: string;
  tenantId: string;
  sessionId: string;
  studentId: string;
  status: AttendanceRecordStatus;
  reason: string | null;
  mediaId: string | null;
  markedBy: string;
  markedAt: string;
  sessionDate: string | null;
}

export interface StudentAttendanceSummaryRecord {
  studentId: string;
  tenantId: string;
  totalRecords: number;
  presentCount: number;
  absentCount: number;
  lateCount: number;
  excusedCount: number;
  absentLast30Days: number;
  recentRecords: readonly AttendanceRecordEntry[];
}

export interface CreateAttendanceSessionPayload {
  classGroupId: string;
  subjectId: string | null;
  sessionDate: string;
  startTime: string | null;
  endTime: string | null;
}

export interface AttendanceMarkPayload {
  studentId: string;
  status: AttendanceRecordStatus;
  reason: string | null;
  mediaId: string | null;
}

export interface BulkAttendancePayload {
  records: readonly AttendanceMarkPayload[];
}

export interface AttendanceSessionsQuery {
  classGroupId: string | null;
  sessionDate: string | null;
  page: number;
  size: number;
}

export type ResourceStateStatus =
  | 'idle'
  | 'loading'
  | 'ready'
  | 'empty'
  | 'error';

export interface ResourceState<T> {
  status: ResourceStateStatus;
  data: T | null;
  message: string;
}

export interface PaginatedResourceState<T> {
  status: ResourceStateStatus;
  page: ApiPageResult<T> | null;
  message: string;
}

export interface ResourceActionState {
  status: 'idle' | 'submitting' | 'error';
  message: string;
}

export interface AttendanceVm {
  tenantLabel: string;
  readinessLabel: string;
  lastUpdatedLabel: string;
  roleLabel: string;
  actorLabel: string;
  actorId: string | null;
  query: AttendanceSessionsQuery;
  selectedSessionId: string | null;
  selectedSession: AttendanceSessionRecord | null;
  selectedStudentId: string | null;
  sessionsState: PaginatedResourceState<AttendanceSessionRecord>;
  sessionRecordsState: PaginatedResourceState<AttendanceRecordEntry>;
  studentSummaryState: ResourceState<StudentAttendanceSummaryRecord>;
  createState: ResourceActionState;
  markState: ResourceActionState;
  closeState: ResourceActionState;
  actionNotice: string;
  hasTeacherRole: boolean;
  canCreateSession: boolean;
  canManageSelectedSession: boolean;
  canMarkSession: boolean;
  canCloseSession: boolean;
  canReadSummary: boolean;
}
