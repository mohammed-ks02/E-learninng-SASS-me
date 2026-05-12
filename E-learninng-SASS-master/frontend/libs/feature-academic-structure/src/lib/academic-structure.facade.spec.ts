import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of } from 'rxjs';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { AcademicStructureApiService } from './academic-structure.api.service';
import { AcademicStructureFacade } from './academic-structure.facade';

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

function createPageResult<T>(content: readonly T[]) {
  return {
    content,
    page: 0,
    size: 6,
    totalElements: content.length,
    totalPages: content.length ? 1 : 0,
    hasPrevious: false,
    hasNext: false,
    isEmpty: content.length === 0,
  };
}

describe('AcademicStructureFacade', () => {
  const session = signal(createReadySession());
  const tenantId = signal('01ARZ3NDEKTSV4RRFFQ69G5FAV');
  const api = {
    listAcademicYears: jest.fn(),
    createAcademicYear: jest.fn(),
    listLevels: jest.fn(),
    createLevel: jest.fn(),
    listClassGroups: jest.fn(),
    createClassGroup: jest.fn(),
    listSubjects: jest.fn(),
    createSubject: jest.fn(),
  };

  beforeEach(() => {
    api.listAcademicYears.mockReset();
    api.createAcademicYear.mockReset();
    api.listLevels.mockReset();
    api.createLevel.mockReset();
    api.listClassGroups.mockReset();
    api.createClassGroup.mockReset();
    api.listSubjects.mockReset();
    api.createSubject.mockReset();

    api.listAcademicYears.mockReturnValue(
      of(
        createPageResult([
          {
            id: 'year-active',
            tenantId: tenantId(),
            name: '2026 / 2027',
            startDate: '2026-09-01',
            endDate: '2027-06-30',
            active: true,
            createdAt: '2026-03-01T10:00:00Z',
          },
        ]),
      ),
    );
    api.listLevels.mockReturnValue(
      of(
        createPageResult([
          {
            id: 'level-1',
            tenantId: tenantId(),
            academicYearId: 'year-active',
            name: 'Primary',
            orderIndex: 1,
            createdAt: '2026-03-01T10:00:00Z',
          },
        ]),
      ),
    );
    api.listClassGroups.mockReturnValue(
      of(
        createPageResult([
          {
            id: 'class-a',
            tenantId: tenantId(),
            levelId: 'level-1',
            name: 'Class A',
            capacity: 30,
            room: 'A-204',
            createdAt: '2026-03-01T10:00:00Z',
          },
        ]),
      ),
    );
    api.listSubjects.mockReturnValue(
      of(
        createPageResult([
          {
            id: 'subject-math',
            tenantId: tenantId(),
            academicYearId: 'year-active',
            name: 'Mathematics',
            code: 'MATH',
            coefficient: 2,
            createdAt: '2026-03-01T10:00:00Z',
          },
        ]),
      ),
    );
    api.createAcademicYear.mockReturnValue(
      of({
        id: 'year-new',
        tenantId: tenantId(),
        name: '2027 / 2028',
        startDate: '2027-09-01',
        endDate: '2028-06-30',
        active: false,
        createdAt: '2026-03-29T10:00:00Z',
      }),
    );
    api.createLevel.mockReturnValue(
      of({
        id: 'level-2',
        tenantId: tenantId(),
        academicYearId: 'year-active',
        name: 'Middle school',
        orderIndex: 2,
        createdAt: '2026-03-29T10:00:00Z',
      }),
    );

    TestBed.configureTestingModule({
      providers: [
        AcademicStructureFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: AcademicStructureApiService,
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

  it('loads academic years and selects the active academic year by default', () => {
    const facade = TestBed.inject(AcademicStructureFacade);
    TestBed.flushEffects();
    TestBed.flushEffects();

    expect(api.listAcademicYears).toHaveBeenCalled();
    expect(api.listLevels).toHaveBeenCalledWith(
      'year-active',
      expect.objectContaining({
        page: 0,
        size: 6,
      }),
    );
    expect(api.listSubjects).toHaveBeenCalledWith(
      'year-active',
      expect.objectContaining({
        page: 0,
        size: 6,
      }),
    );
    expect(facade.vm().selectedAcademicYearId).toBe('year-active');
    expect(facade.vm().selectedLevelId).toBe('level-1');
  });

  it('creates an academic year and keeps the new selection in state', async () => {
    const facade = TestBed.inject(AcademicStructureFacade);

    const result = await facade.createAcademicYear({
      name: '2027 / 2028',
      startDate: '2027-09-01',
      endDate: '2028-06-30',
      active: false,
    });

    expect(result).toBe(true);
    expect(api.createAcademicYear).toHaveBeenCalledWith({
      name: '2027 / 2028',
      startDate: '2027-09-01',
      endDate: '2028-06-30',
      active: false,
    });
    expect(facade.vm().selectedAcademicYearId).toBe('year-new');
  });

  it('requires an academic year before creating a subject', async () => {
    const facade = TestBed.inject(AcademicStructureFacade);
    facade.selectAcademicYear(null);

    const result = await facade.createSubject({
      name: 'Science',
      code: 'SCI',
      coefficient: 2,
    });

    expect(result).toBe(false);
    expect(api.createSubject).not.toHaveBeenCalled();
    expect(facade.vm().subjectCreateState.message).toContain(
      'Choose an academic year',
    );
  });
});
