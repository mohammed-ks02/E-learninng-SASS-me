import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of } from 'rxjs';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { AdmissionsApiService } from './admissions.api.service';
import { AdmissionsFacade } from './admissions.facade';

function createReadySession(): AuthSessionSnapshot {
  return {
    appId: 'school',
    status: 'ready',
    isAuthenticated: true,
    actorId: 'school-admin',
    accessToken: 'token',
    roles: ['SCHOOL_ADMIN'],
    tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
    activeTenant: {
      scope: 'tenant',
      tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
      source: 'session',
    },
  };
}

function createPageResult<T>(
  content: readonly T[],
  page = 0,
  size = 10,
) {
  return {
    content,
    page,
    size,
    totalElements: content.length,
    totalPages: content.length ? 1 : 0,
    hasPrevious: false,
    hasNext: false,
    isEmpty: content.length === 0,
  };
}

describe('AdmissionsFacade', () => {
  const session = signal(createReadySession());
  const tenantId = signal('01ARZ3NDEKTSV4RRFFQ69G5FAV');
  const api = {
    listAdmissions: jest.fn(),
    getAdmission: jest.fn(),
    listAdmissionDocuments: jest.fn(),
    reviewAdmission: jest.fn(),
    approveAdmission: jest.fn(),
    rejectAdmission: jest.fn(),
  };

  let currentAdmission = {
    id: 'admission-1',
    tenantId: tenantId(),
    academicYearId: 'year-1',
    levelId: 'level-1',
    studentFirstName: 'Aya',
    studentLastName: 'Diallo',
    studentBirthDate: '2017-03-10',
    parentId: 'parent-1',
    status: 'SUBMITTED' as const,
    rejectionReason: null,
    submittedAt: '2026-03-29T08:00:00Z',
    reviewedAt: null,
    reviewedBy: null,
    createdAt: '2026-03-29T08:00:00Z',
    updatedAt: '2026-03-29T08:00:00Z',
  };
  let queueAdmissions: readonly typeof currentAdmission[] = [currentAdmission];

  beforeEach(() => {
    currentAdmission = {
      id: 'admission-1',
      tenantId: tenantId(),
      academicYearId: 'year-1',
      levelId: 'level-1',
      studentFirstName: 'Aya',
      studentLastName: 'Diallo',
      studentBirthDate: '2017-03-10',
      parentId: 'parent-1',
      status: 'SUBMITTED',
      rejectionReason: null,
      submittedAt: '2026-03-29T08:00:00Z',
      reviewedAt: null,
      reviewedBy: null,
      createdAt: '2026-03-29T08:00:00Z',
      updatedAt: '2026-03-29T08:00:00Z',
    };
    queueAdmissions = [currentAdmission];

    api.listAdmissions.mockReset();
    api.getAdmission.mockReset();
    api.listAdmissionDocuments.mockReset();
    api.reviewAdmission.mockReset();
    api.approveAdmission.mockReset();
    api.rejectAdmission.mockReset();

    api.listAdmissions.mockImplementation(() =>
      of(createPageResult(queueAdmissions)),
    );
    api.getAdmission.mockImplementation(() => of(currentAdmission));
    api.listAdmissionDocuments.mockImplementation(() =>
      of(
        createPageResult(
          [
            {
              id: 'doc-1',
              tenantId: tenantId(),
              admissionId: 'admission-1',
              documentType: 'BIRTH_CERTIFICATE',
              mediaId: 'media-1',
              uploadedAt: '2026-03-29T09:00:00Z',
            },
          ],
          0,
          5,
        ),
      ),
    );
    api.reviewAdmission.mockImplementation(() => {
      currentAdmission = {
        ...currentAdmission,
        status: 'UNDER_REVIEW',
        reviewedAt: '2026-03-29T11:00:00Z',
        reviewedBy: 'director-1',
        updatedAt: '2026-03-29T11:00:00Z',
      };
      queueAdmissions = [currentAdmission];

      return of(currentAdmission);
    });
    api.approveAdmission.mockImplementation(() => {
      currentAdmission = {
        ...currentAdmission,
        status: 'APPROVED',
        reviewedAt: '2026-03-29T11:30:00Z',
        reviewedBy: 'director-1',
        updatedAt: '2026-03-29T11:30:00Z',
      };
      queueAdmissions = [currentAdmission];

      return of({
        id: 'student-1',
        tenantId: tenantId(),
        keycloakUserId: null,
        admissionId: currentAdmission.id,
        firstName: currentAdmission.studentFirstName,
        lastName: currentAdmission.studentLastName,
        birthDate: currentAdmission.studentBirthDate,
        classGroupId: null,
        levelId: currentAdmission.levelId,
        status: 'ACTIVE',
        enrolledAt: '2026-03-29T11:35:00Z',
        createdAt: '2026-03-29T11:35:00Z',
        updatedAt: '2026-03-29T11:35:00Z',
      });
    });
    api.rejectAdmission.mockImplementation(() => {
      currentAdmission = {
        ...currentAdmission,
        status: 'REJECTED',
        rejectionReason: 'Missing prerequisite documents.',
        reviewedAt: '2026-03-29T11:40:00Z',
        reviewedBy: 'director-1',
        updatedAt: '2026-03-29T11:40:00Z',
      };
      queueAdmissions = [currentAdmission];

      return of(currentAdmission);
    });

    TestBed.configureTestingModule({
      providers: [
        AdmissionsFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: AdmissionsApiService,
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

  it('loads the admissions list, detail record, and supporting documents', () => {
    const facade = TestBed.inject(AdmissionsFacade);
    TestBed.flushEffects();

    facade.setAdmissionId('admission-1');
    TestBed.flushEffects();

    expect(api.listAdmissions).toHaveBeenCalledWith(
      expect.objectContaining({
        status: 'ALL',
        sort: 'submittedAt,desc',
        page: 0,
        size: 10,
      }),
    );
    expect(api.getAdmission).toHaveBeenCalledWith('admission-1');
    expect(api.listAdmissionDocuments).toHaveBeenCalledWith('admission-1', 0, 5);
    expect(facade.vm().detailState.data?.id).toBe('admission-1');
    expect(facade.vm().documentsState.page?.content[0]?.documentType).toBe(
      'BIRTH_CERTIFICATE',
    );
  });

  it('moves an admission to review and refreshes the list state', async () => {
    const facade = TestBed.inject(AdmissionsFacade);
    TestBed.flushEffects();

    facade.setAdmissionId('admission-1');
    TestBed.flushEffects();

    const result = await facade.reviewAdmission();
    TestBed.flushEffects();

    expect(result).toBe(true);
    expect(api.reviewAdmission).toHaveBeenCalledWith('admission-1');
    expect(facade.vm().detailState.data?.status).toBe('UNDER_REVIEW');
    expect(facade.vm().actionNotice).toContain('under review');
    expect(api.listAdmissions).toHaveBeenCalledTimes(2);
  });

  it('approves an admission and stores the created student record', async () => {
    const facade = TestBed.inject(AdmissionsFacade);
    TestBed.flushEffects();

    facade.setAdmissionId('admission-1');
    TestBed.flushEffects();

    const result = await facade.approveAdmission({
      keycloakUserId: null,
      classGroupId: null,
      medicalNotes: null,
    });
    TestBed.flushEffects();

    expect(result).toBe(true);
    expect(api.approveAdmission).toHaveBeenCalledWith('admission-1', {
      keycloakUserId: null,
      classGroupId: null,
      medicalNotes: null,
    });
    expect(facade.vm().detailState.data?.status).toBe('APPROVED');
    expect(facade.vm().latestApprovedStudent?.id).toBe('student-1');
    expect(api.getAdmission).toHaveBeenCalledTimes(2);
  });

  it('rejects an admission and keeps the rejection reason in detail state', async () => {
    const facade = TestBed.inject(AdmissionsFacade);
    TestBed.flushEffects();

    facade.setAdmissionId('admission-1');
    TestBed.flushEffects();

    const result = await facade.rejectAdmission({
      reason: 'Missing prerequisite documents.',
    });
    TestBed.flushEffects();

    expect(result).toBe(true);
    expect(api.rejectAdmission).toHaveBeenCalledWith('admission-1', {
      reason: 'Missing prerequisite documents.',
    });
    expect(facade.vm().detailState.data?.status).toBe('REJECTED');
    expect(facade.vm().detailState.data?.rejectionReason).toContain('Missing');
  });
});
