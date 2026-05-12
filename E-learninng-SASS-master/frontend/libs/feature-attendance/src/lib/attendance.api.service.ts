import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import {
  AttendanceRecordEntry,
  AttendanceSessionRecord,
  AttendanceSessionsQuery,
  BulkAttendancePayload,
  CreateAttendanceSessionPayload,
  StudentAttendanceSummaryRecord,
} from './attendance.models';

@Injectable({
  providedIn: 'root',
})
export class AttendanceApiService {
  private readonly apiClient = inject(ApiClientService);

  listSessions(query: AttendanceSessionsQuery) {
    return this.apiClient.getPage<AttendanceSessionRecord>(
      'sis',
      'attendance/sessions',
      {
        page: query.page,
        size: query.size,
      },
      {
        params: {
          classGroupId: query.classGroupId,
          date: query.sessionDate,
        },
      },
    );
  }

  createSession(payload: CreateAttendanceSessionPayload) {
    return this.apiClient.post<
      AttendanceSessionRecord,
      CreateAttendanceSessionPayload
    >('sis', 'attendance/sessions', payload);
  }

  bulkMarkAttendance(sessionId: string, payload: BulkAttendancePayload) {
    return this.apiClient.post<
      readonly AttendanceRecordEntry[],
      BulkAttendancePayload
    >('sis', `attendance/sessions/${sessionId}/records`, payload);
  }

  closeSession(sessionId: string) {
    return this.apiClient.patch<AttendanceSessionRecord, null>(
      'sis',
      `attendance/sessions/${sessionId}/close`,
      null,
    );
  }

  listSessionRecords(sessionId: string, page: number, size: number) {
    return this.apiClient.getPage<AttendanceRecordEntry>(
      'sis',
      `attendance/sessions/${sessionId}/records`,
      {
        page,
        size,
      },
    );
  }

  getStudentSummary(studentId: string) {
    return this.apiClient.get<StudentAttendanceSummaryRecord>(
      'sis',
      `attendance/students/${studentId}/summary`,
    );
  }
}
