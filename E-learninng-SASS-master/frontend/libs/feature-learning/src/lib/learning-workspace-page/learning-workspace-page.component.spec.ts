import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import {
  ActivatedRoute,
  Router,
  convertToParamMap,
} from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { LearningFacade } from '../learning.facade';
import { LearningWorkspacePageComponent } from './learning-workspace-page.component';

describe('LearningWorkspacePageComponent', () => {
  const queryParamMap$ = new BehaviorSubject(
    convertToParamMap({
      view: 'assessments',
    }),
  );
  let currentParamMap = convertToParamMap({
    view: 'assessments',
  });

  const router = {
    navigate: jest.fn().mockResolvedValue(true),
  };

  const facade = {
    vm: signal({
      tenantLabel: 'Tenant 01ARZ3',
      readinessLabel: 'Live learning service',
      lastUpdatedLabel: 'Updated Mar 29, 10:00 AM',
      roleLabel: 'TEACHER, SCHOOL_ADMIN',
      actorLabel: 'teacher-1',
      actorId: 'teacher-1',
      assessmentsQuery: {
        classGroupId: 'class-1',
        page: 0,
        size: 10,
      },
      reportCardsQuery: {
        studentId: null,
        page: 0,
        size: 10,
      },
      selectedAssessmentId: null,
      selectedAssessment: null,
      assessmentsState: {
        status: 'ready' as const,
        page: {
          content: [
            {
              id: 'assessment-1',
              tenantId: 'tenant-1',
              academicYearId: 'year-1',
              classGroupId: 'class-1',
              subjectId: 'subject-1',
              teacherId: 'teacher-1',
              title: 'Midterm',
              assessmentDate: '2026-03-29',
              maxScore: 20,
              coefficient: 2,
              published: false,
              publishedAt: null,
              createdAt: '2026-03-29T08:00:00Z',
            },
          ],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          hasPrevious: false,
          hasNext: false,
          isEmpty: false,
        },
        message: '',
      },
      gradesState: {
        status: 'idle' as const,
        page: null,
        message: 'Select one assessment to load grade rows.',
      },
      reportCardsState: {
        status: 'ready' as const,
        page: {
          content: [],
          page: 0,
          size: 10,
          totalElements: 0,
          totalPages: 0,
          hasPrevious: false,
          hasNext: false,
          isEmpty: true,
        },
        message: '',
      },
      latestPdfAccess: null,
      createAssessmentState: {
        status: 'idle' as const,
        message: '',
      },
      saveGradesState: {
        status: 'idle' as const,
        message: '',
      },
      publishAssessmentState: {
        status: 'idle' as const,
        message: '',
      },
      generateReportCardState: {
        status: 'idle' as const,
        message: '',
      },
      publishReportCardState: {
        status: 'idle' as const,
        message: '',
      },
      pdfState: {
        status: 'idle' as const,
        message: '',
      },
      actionNotice: '',
      hasTeacherRole: true,
      hasSchoolAdminRole: true,
      hasDirectionRole: false,
      canReadAssessments: true,
      canCreateAssessment: true,
      canManageSelectedAssessment: false,
      canPublishSelectedAssessment: false,
      canReadReportCards: true,
      canGenerateReportCards: true,
      canPublishReportCards: true,
    }),
    setAssessmentId: jest.fn(),
    refreshAssessments: jest.fn(),
    refreshSelectedAssessmentContext: jest.fn(),
    refreshReportCards: jest.fn(),
    selectAssessment: jest.fn(),
  };

  beforeEach(async () => {
    currentParamMap = convertToParamMap({
      view: 'assessments',
    });
    queryParamMap$.next(currentParamMap);

    router.navigate.mockClear();
    facade.setAssessmentId.mockReset();
    facade.refreshAssessments.mockReset();
    facade.refreshSelectedAssessmentContext.mockReset();
    facade.refreshReportCards.mockReset();
    facade.selectAssessment.mockReset();

    await TestBed.configureTestingModule({
      imports: [LearningWorkspacePageComponent],
      providers: [
        {
          provide: Router,
          useValue: router,
        },
        {
          provide: ActivatedRoute,
          useValue: {
            queryParamMap: queryParamMap$.asObservable(),
            snapshot: {
              get queryParamMap() {
                return currentParamMap;
              },
            },
          },
        },
      ],
    })
      .overrideComponent(LearningWorkspacePageComponent, {
        set: {
          providers: [
            {
              provide: LearningFacade,
              useValue: facade,
            },
          ],
        },
      })
      .compileComponents();
  });

  it('keeps the learning route inside the shell while moving from assessments to grades and back', async () => {
    const fixture = TestBed.createComponent(LearningWorkspacePageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Assessments',
    );
    expect(facade.setAssessmentId).toHaveBeenCalledWith(null);

    clickButton(fixture.nativeElement as HTMLElement, 'Grades');

    expect(facade.selectAssessment).toHaveBeenCalledWith(
      expect.objectContaining({
        id: 'assessment-1',
      }),
    );
    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        view: 'grades',
        assessmentId: 'assessment-1',
      },
    });

    currentParamMap = convertToParamMap({
      view: 'grades',
      assessmentId: 'assessment-1',
    });
    queryParamMap$.next(currentParamMap);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Grade entry',
    );

    clickButton(fixture.nativeElement as HTMLElement, 'Back to assessments');

    expect(router.navigate).toHaveBeenLastCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        view: null,
        assessmentId: null,
      },
    });
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
