import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { AttendanceApiService } from './attendance.api.service';

describe('AttendanceApiService', () => {
  const apiClient = {
    get: jest.fn(),
    getPage: jest.fn(),
    post: jest.fn(),
    patch: jest.fn(),
  };

  beforeEach(() => {
    apiClient.get.mockReset();
    apiClient.getPage.mockReset();
    apiClient.post.mockReset();
    apiClient.patch.mockReset();
    apiClient.get.mockReturnValue(of(null));
    apiClient.getPage.mockReturnValue(of(null));
    apiClient.post.mockReturnValue(of(null));
    apiClient.patch.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        AttendanceApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('maps session list filters onto the tenant-scoped attendance endpoint', () => {
    const service = TestBed.inject(AttendanceApiService);

    service.listSessions({
      classGroupId: 'class-1',
      sessionDate: '2026-03-29',
      page: 2,
      size: 25,
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'sis',
      'attendance/sessions',
      {
        page: 2,
        size: 25,
      },
      {
        params: {
          classGroupId: 'class-1',
          date: '2026-03-29',
        },
      },
    );
  });

  it('creates and bulk marks attendance sessions through the canonical SIS routes', () => {
    const service = TestBed.inject(AttendanceApiService);

    service.createSession({
      classGroupId: 'class-1',
      subjectId: 'subject-1',
      sessionDate: '2026-03-29',
      startTime: '08:00',
      endTime: '09:00',
    });
    service.bulkMarkAttendance('session-1', {
      records: [
        {
          studentId: 'student-1',
          status: 'PRESENT',
          reason: null,
          mediaId: null,
        },
      ],
    });

    expect(apiClient.post).toHaveBeenNthCalledWith(1, 'sis', 'attendance/sessions', {
      classGroupId: 'class-1',
      subjectId: 'subject-1',
      sessionDate: '2026-03-29',
      startTime: '08:00',
      endTime: '09:00',
    });
    expect(apiClient.post).toHaveBeenNthCalledWith(
      2,
      'sis',
      'attendance/sessions/session-1/records',
      {
        records: [
          {
            studentId: 'student-1',
            status: 'PRESENT',
            reason: null,
            mediaId: null,
          },
        ],
      },
    );
  });

  it('loads session records, student summary, and close operations without hardcoded URLs', () => {
    const service = TestBed.inject(AttendanceApiService);

    service.listSessionRecords('session-1', 1, 20);
    service.getStudentSummary('student-1');
    service.closeSession('session-1');

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'sis',
      'attendance/sessions/session-1/records',
      {
        page: 1,
        size: 20,
      },
    );
    expect(apiClient.get).toHaveBeenCalledWith(
      'sis',
      'attendance/students/student-1/summary',
    );
    expect(apiClient.patch).toHaveBeenCalledWith(
      'sis',
      'attendance/sessions/session-1/close',
      null,
    );
  });
});
