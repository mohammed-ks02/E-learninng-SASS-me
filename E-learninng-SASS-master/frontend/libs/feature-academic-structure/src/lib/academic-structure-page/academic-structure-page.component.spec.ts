import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideRouter } from '@angular/router';
import { AcademicStructureFacade } from '../academic-structure.facade';
import { AcademicStructurePageComponent } from './academic-structure-page.component';

describe('AcademicStructurePageComponent', () => {
  const facade = {
    vm: signal({
      tenantLabel: 'Tenant 01ARZ3',
      readinessLabel: 'Live tenant-service data',
      lastUpdatedLabel: 'Updated Mar 29, 10:00 AM',
      metrics: [
        {
          label: 'Academic years',
          value: '1',
          note: 'Tenant-scoped yearly structures exposed by tenant-service.',
        },
      ],
      selectedAcademicYearId: 'year-active',
      selectedLevelId: 'level-1',
      academicYearOptions: [
        {
          id: 'year-active',
          label: '2026 / 2027',
          description: 'Sep 1, 2026 to Jun 30, 2027 - active',
        },
      ],
      levelOptions: [
        {
          id: 'level-1',
          label: 'Primary',
          description: 'Order 1',
        },
      ],
      academicYearsState: {
        status: 'ready',
        page: {
          content: [
            {
              id: 'year-active',
              tenantId: 'tenant',
              name: '2026 / 2027',
              startDate: '2026-09-01',
              endDate: '2027-06-30',
              active: true,
              createdAt: '2026-03-01T10:00:00Z',
            },
          ],
          page: 0,
          size: 6,
          totalElements: 1,
          totalPages: 1,
          hasPrevious: false,
          hasNext: false,
          isEmpty: false,
        },
        message: '',
      },
      levelsState: {
        status: 'ready',
        page: {
          content: [],
          page: 0,
          size: 6,
          totalElements: 0,
          totalPages: 0,
          hasPrevious: false,
          hasNext: false,
          isEmpty: true,
        },
        message: '',
      },
      classesState: {
        status: 'idle',
        page: null,
        message: 'Select a level to review classes.',
      },
      subjectsState: {
        status: 'idle',
        page: null,
        message: 'Select an academic year to review subjects.',
      },
      academicYearCreateState: {
        status: 'idle',
        message: '',
      },
      levelCreateState: {
        status: 'idle',
        message: '',
      },
      classGroupCreateState: {
        status: 'idle',
        message: '',
      },
      subjectCreateState: {
        status: 'idle',
        message: '',
      },
    }),
    refreshAll: jest.fn(),
    resetCreateState: jest.fn(),
    setAcademicYearsPage: jest.fn(),
    setLevelsPage: jest.fn(),
    setClassGroupsPage: jest.fn(),
    setSubjectsPage: jest.fn(),
    selectAcademicYear: jest.fn(),
    selectLevel: jest.fn(),
    createAcademicYear: jest.fn().mockResolvedValue(true),
    createLevel: jest.fn().mockResolvedValue(true),
    createClassGroup: jest.fn().mockResolvedValue(true),
    createSubject: jest.fn().mockResolvedValue(true),
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AcademicStructurePageComponent],
      providers: [provideRouter([])],
    })
      .overrideComponent(AcademicStructurePageComponent, {
        set: {
          providers: [
            {
              provide: AcademicStructureFacade,
              useValue: facade,
            },
          ],
        },
      })
      .compileComponents();
  });

  it('renders the academic structure route shell with the academic year table', async () => {
    const fixture = TestBed.createComponent(AcademicStructurePageComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.textContent).toContain('Academic structure workspace');
    expect(compiled.textContent).toContain('Academic years');
    expect(compiled.textContent).toContain('2026 / 2027');
  });
});
