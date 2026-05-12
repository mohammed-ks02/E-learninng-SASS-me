import { computed, PLATFORM_ID, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ApiClientService } from '@frontend/api-client';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { of, throwError } from 'rxjs';
import { SchoolDashboardFacade } from './school-dashboard.facade';

class ApiClientServiceStub {
  readonly getPage = jest.fn();
  readonly get = jest.fn();
}

class AuthSessionFacadeStub {
  private readonly state = signal<AuthSessionSnapshot>({
    appId: 'school',
    status: 'ready',
    isAuthenticated: true,
    actorId: 'actor-1',
    accessToken: 'token',
    roles: ['SCHOOL_ADMIN', 'DIRECTION'],
    tenantId: '01TENANTABCDEFGH1234567890',
    activeTenant: {
      scope: 'tenant',
      tenantId: '01TENANTABCDEFGH1234567890',
      source: 'session',
    },
  });

  readonly session = computed(() => this.state());
}

class TenantContextServiceStub {
  private readonly state = signal<string | null>('01TENANTABCDEFGH1234567890');
  readonly tenantId = computed(() => this.state());
}

describe('SchoolDashboardFacade', () => {
  let apiClient: ApiClientServiceStub;

  beforeEach(() => {
    apiClient = new ApiClientServiceStub();

    TestBed.configureTestingModule({
      providers: [
        SchoolDashboardFacade,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
        {
          provide: AuthSessionFacade,
          useClass: AuthSessionFacadeStub,
        },
        {
          provide: TenantContextService,
          useClass: TenantContextServiceStub,
        },
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
      ],
    });
  });

  it('builds the live dashboard vm from backend responses', () => {
    apiClient.getPage.mockImplementation(
      (service: string, resourcePath: string) => {
        if (service === 'sis' && resourcePath === 'admissions') {
          return of({
            content: [
              {
                id: 'ad-1',
                academicYearId: 'year-1',
                levelId: 'level-1',
                studentFirstName: 'Aya',
                studentLastName: 'Diallo',
                status: 'SUBMITTED',
                submittedAt: '2026-03-29T08:30:00Z',
                reviewedAt: null,
              },
            ],
            page: 0,
            size: 5,
            totalElements: 3,
            totalPages: 1,
            hasPrevious: false,
            hasNext: false,
            isEmpty: false,
          });
        }

        if (service === 'sis' && resourcePath === 'attendance/sessions') {
          return of({
            content: [
              {
                id: 'session-1',
                classGroupId: 'class-1',
                subjectId: 'subject-1',
                teacherId: 'teacher-1',
                sessionDate: '2026-03-29',
                startTime: '08:00:00',
                endTime: '09:00:00',
                status: 'OPEN',
              },
            ],
            page: 0,
            size: 5,
            totalElements: 2,
            totalPages: 1,
            hasPrevious: false,
            hasNext: false,
            isEmpty: false,
          });
        }

        if (service === 'finance' && resourcePath === 'reports/unpaid') {
          return of({
            content: [],
            page: 0,
            size: 1,
            totalElements: 4,
            totalPages: 4,
            hasPrevious: false,
            hasNext: true,
            isEmpty: true,
          });
        }

        if (service === 'comm' && resourcePath === 'notifications') {
          return of({
            content: [
              {
                id: 'notif-1',
                type: 'ATTENDANCE_ALERT',
                title: 'Attendance alert',
                body: 'Student absent twice this week.',
                readAt: null,
                createdAt: '2026-03-29T10:00:00Z',
              },
            ],
            page: 0,
            size: 6,
            totalElements: 5,
            totalPages: 1,
            hasPrevious: false,
            hasNext: false,
            isEmpty: false,
          });
        }

        throw new Error(`Unhandled page request ${service}/${resourcePath}`);
      },
    );

    apiClient.get.mockImplementation((service: string, resourcePath: string) => {
      if (service === 'finance' && resourcePath === 'reports/collections') {
        return of({
          content: [
            {
              id: 'payment-1',
              invoiceId: 'invoice-1',
              amount: 1500,
              currency: 'MAD',
              method: 'CASH',
              reference: 'RCPT-1',
              paidAt: '2026-03-28T12:00:00Z',
              receiptMediaId: 'receipt-1',
            },
          ],
          page: 0,
          size: 5,
          totalElements: 1,
          totalPages: 1,
          from: '2026-03-01T00:00:00Z',
          to: '2026-03-29T23:59:59Z',
          totalsByCurrency: {
            MAD: 1500,
          },
        });
      }

      throw new Error(`Unhandled get request ${service}/${resourcePath}`);
    });

    const facade = TestBed.inject(SchoolDashboardFacade);
    TestBed.flushEffects();

    expect(
      facade.vm().metrics.some((metric) => metric.label === 'Admissions'),
    ).toBe(true);
    expect(facade.vm().admissions.status).toBe('ready');
    expect(facade.vm().payments.status).toBe('ready');
    expect(facade.vm().notifications.status).toBe('ready');
    expect(facade.vm().operations.status).toBe('ready');
  });

  it('keeps other widgets alive when one backend feed fails', () => {
    apiClient.getPage.mockImplementation(
      (service: string, resourcePath: string) => {
        if (service === 'sis' && resourcePath === 'admissions') {
          return throwError(() => new Error('SIS unavailable'));
        }

        if (service === 'sis' && resourcePath === 'attendance/sessions') {
          return of({
            content: [],
            page: 0,
            size: 5,
            totalElements: 0,
            totalPages: 0,
            hasPrevious: false,
            hasNext: false,
            isEmpty: true,
          });
        }

        if (service === 'finance' && resourcePath === 'reports/unpaid') {
          return of({
            content: [],
            page: 0,
            size: 1,
            totalElements: 0,
            totalPages: 0,
            hasPrevious: false,
            hasNext: false,
            isEmpty: true,
          });
        }

        if (service === 'comm' && resourcePath === 'notifications') {
          return of({
            content: [
              {
                id: 'notif-1',
                type: 'PAYMENT_OVERDUE',
                title: 'Invoice overdue',
                body: 'Follow up with the parent account.',
                readAt: null,
                createdAt: '2026-03-29T10:00:00Z',
              },
            ],
            page: 0,
            size: 6,
            totalElements: 1,
            totalPages: 1,
            hasPrevious: false,
            hasNext: false,
            isEmpty: false,
          });
        }

        throw new Error(`Unhandled page request ${service}/${resourcePath}`);
      },
    );

    apiClient.get.mockReturnValue(
      of({
        content: [],
        page: 0,
        size: 5,
        totalElements: 0,
        totalPages: 0,
        from: '2026-03-01T00:00:00Z',
        to: '2026-03-29T23:59:59Z',
        totalsByCurrency: {},
      }),
    );

    const facade = TestBed.inject(SchoolDashboardFacade);
    TestBed.flushEffects();

    expect(facade.vm().admissions.status).toBe('error');
    expect(facade.vm().notifications.status).toBe('ready');
    expect(facade.vm().operations.status).toBe('ready');
  });
});
