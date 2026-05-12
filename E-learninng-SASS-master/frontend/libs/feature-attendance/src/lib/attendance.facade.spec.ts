import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of, throwError } from 'rxjs';
import {
  ApiRequestError,
} from '@frontend/api-client';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import {
  createTestApiPageResult,
  createTestSessionSnapshot,
} from '@frontend/shared-utils';
import { AttendanceApiService } from './attendance.api.service';
import { AttendanceFacade } from './attendance.facade';
import {
  AttendanceRecordEntry,
  AttendanceSessionRecord,
  BulkAttendancePayload,
  CreateAttendanceSessionPayload,
  StudentAttendanceSummaryRecord,
} from './attendance.models';

describe('AttendanceFacade', () => {
  const session = signal(
    createTestSessionSnapshot({
      appId: 'school',
      roles: ['TEACHER'],
      actorId: 'teacher-1',
    }),
  );
  const tenantId = signal('01ARZ3NDEKTSV4RRFFQ69G5FAV');
  const api = {
    listSessions: jest.fn(),
    createSession: jest.fn(),
    bulkMarkAttendance: jest.fn(),
    closeSession: jest.fn(),
    listSessionRecords: jest.fn(),
    getStudentSummary: jest.fn(),
  };

  let currentSession: AttendanceSessionRecord;
  let currentRecords: AttendanceRecordEntry[];
  let currentSummary: StudentAttendanceSummaryRecord;

  beforeEach(() => {
    session.set(
      createTestSessionSnapshot({
        appId: 'school',
        roles: ['TEACHER'],
        actorId: 'teacher-1',
      }),
    );
    tenantId.set('01ARZ3NDEKTSV4RRFFQ69G5FAV');

    currentSession = {
      id: 'session-1',
      tenantId: tenantId(),
      classGroupId: 'class-1',
      subjectId: 'subject-1',
      teacherId: 'teacher-1',
      sessionDate: '2026-03-29',
      startTime: '08:00',
      endTime: '09:00',
      status: 'OPEN',
      createdAt: '2026-03-29T08:00:00Z',
    };
    currentRecords = [
      {
        id: 'record-1',
        tenantId: tenantId(),
        sessionId: currentSession.id,
        studentId: 'student-1',
        status: 'PRESENT',
        reason: null,
        mediaId: null,
        markedBy: 'teacher-1',
        markedAt: '2026-03-29T08:15:00Z',
        sessionDate: '2026-03-29',
      },
    ];
    currentSummary = {
      studentId: 'student-1',
      tenantId: tenantId(),
      totalRecords: 1,
      presentCount: 1,
      absentCount: 0,
      lateCount: 0,
      excusedCount: 0,
      absentLast30Days: 0,
      recentRecords: currentRecords,
    };

    api.listSessions.mockReset();
    api.createSession.mockReset();
    api.bulkMarkAttendance.mockReset();
    api.closeSession.mockReset();
    api.listSessionRecords.mockReset();
    api.getStudentSummary.mockReset();

    api.listSessions.mockImplementation(() =>
      of(createTestApiPageResult([currentSession], { size: 10 })),
    );
    api.createSession.mockImplementation((payload: CreateAttendanceSessionPayload) => {
      currentSession = {
        ...currentSession,
        id: 'session-2',
        classGroupId: payload.classGroupId,
        subjectId: payload.subjectId,
        sessionDate: payload.sessionDate,
        startTime: payload.startTime,
        endTime: payload.endTime,
      };

      return of(currentSession);
    });
    api.bulkMarkAttendance.mockImplementation(
      (_sessionId: string, payload: BulkAttendancePayload) => {
        currentRecords = payload.records.map((record, index: number) => ({
          id: `record-${index + 1}`,
          tenantId: tenantId(),
          sessionId: currentSession.id,
          studentId: record.studentId,
          status: record.status,
          reason: record.reason,
          mediaId: record.mediaId,
          markedBy: 'teacher-1',
          markedAt: '2026-03-29T08:20:00Z',
          sessionDate: currentSession.sessionDate,
        }));
        currentSummary = {
          ...currentSummary,
          studentId: payload.records[0]?.studentId ?? 'student-1',
          totalRecords: currentRecords.length,
          presentCount: currentRecords.filter(
            (record) => record.status === 'PRESENT',
          ).length,
          absentCount: currentRecords.filter(
            (record) => record.status === 'ABSENT',
          ).length,
          recentRecords: currentRecords,
        };

        return of(currentRecords);
      },
    );
    api.closeSession.mockImplementation(() => {
      currentSession = {
        ...currentSession,
        status: 'CLOSED',
      };

      return of(currentSession);
    });
    api.listSessionRecords.mockImplementation(() =>
      of(createTestApiPageResult(currentRecords, { size: 20 })),
    );
    api.getStudentSummary.mockImplementation(() => of(currentSummary));

    TestBed.configureTestingModule({
      providers: [
        AttendanceFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: AttendanceApiService,
          useValue: api,
        },
        {
          provide: AuthSessionFacade,
          useValue: {
            session,
          },
        },
        {
          provide: TenantContextService,
          useValue: {
            tenantId,
          },
        },
      ],
    });
  });

  it('loads sessions, records, and student summary for a teacher-owned attendance context', () => {
    const facade = TestBed.inject(AttendanceFacade);
    TestBed.flushEffects();

    facade.selectSession(currentSession);
    facade.setStudentId('student-1');
    TestBed.flushEffects();

    expect(api.listSessions).toHaveBeenCalledWith({
      classGroupId: null,
      sessionDate: null,
      page: 0,
      size: 10,
    });
    expect(api.listSessionRecords).toHaveBeenCalledWith('session-1', 0, 20);
    expect(api.getStudentSummary).toHaveBeenCalledWith('student-1');
    expect(facade.vm().selectedSession?.id).toBe('session-1');
    expect(facade.vm().canCreateSession).toBe(true);
    expect(facade.vm().canMarkSession).toBe(true);
    expect(facade.vm().studentSummaryState.data?.studentId).toBe('student-1');
  });

  it('supports create, bulk mark, and close workflows without blocking the rest of the state tree', async () => {
    const facade = TestBed.inject(AttendanceFacade);
    TestBed.flushEffects();

    const createdSession = await facade.createSession({
      classGroupId: 'class-2',
      subjectId: 'subject-2',
      sessionDate: '2026-03-30',
      startTime: '10:00',
      endTime: '11:00',
    });
    TestBed.flushEffects();
    facade.setStudentId('student-1');
    TestBed.flushEffects();

    const marked = await facade.bulkMarkAttendance({
      records: [
        {
          studentId: 'student-1',
          status: 'ABSENT',
          reason: 'Medical',
          mediaId: null,
        },
      ],
    });
    TestBed.flushEffects();

    const closed = await facade.closeSession();
    TestBed.flushEffects();

    expect(createdSession?.id).toBe('session-2');
    expect(api.bulkMarkAttendance).toHaveBeenCalledWith('session-2', {
      records: [
        {
          studentId: 'student-1',
          status: 'ABSENT',
          reason: 'Medical',
          mediaId: null,
        },
      ],
    });
    expect(marked).toBe(true);
    expect(closed).toBe(true);
    expect(facade.vm().selectedSession?.status).toBe('CLOSED');
    expect(facade.vm().canCloseSession).toBe(false);
    expect(facade.vm().actionNotice).toBe('Attendance session closed.');
  });

  it('maps attendance validation and gateway failures into deterministic action messages', async () => {
    api.createSession.mockReturnValueOnce(
      throwError(
        () =>
          new ApiRequestError({
            status: 0,
            code: 'NETWORK_ERROR',
            message: 'Gateway offline',
            validationErrors: [],
            correlationId: 'corr-1',
            timestamp: '2026-03-29T08:00:00.000Z',
            isNetworkError: true,
            isRetryable: true,
          }),
      ),
    );

    const facade = TestBed.inject(AttendanceFacade);
    TestBed.flushEffects();

    const createdSession = await facade.createSession({
      classGroupId: 'class-2',
      subjectId: null,
      sessionDate: '2026-03-30',
      startTime: null,
      endTime: null,
    });

    expect(createdSession).toBeNull();
    expect(facade.vm().createState.status).toBe('error');
    expect(facade.vm().createState.message).toBe(
      'The SIS gateway is currently unreachable.',
    );
  });
});
