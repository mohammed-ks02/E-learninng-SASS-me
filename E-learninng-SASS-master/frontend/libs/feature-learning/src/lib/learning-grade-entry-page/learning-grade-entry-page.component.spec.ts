import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { LearningFacade } from '../learning.facade';
import { LearningGradeEntryPageComponent } from './learning-grade-entry-page.component';

describe('LearningGradeEntryPageComponent', () => {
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
      selectedAssessmentId: 'assessment-1',
      selectedAssessment: {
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
      assessmentsState: {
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
      gradesState: {
        status: 'ready' as const,
        page: {
          content: [
            {
              id: 'grade-1',
              tenantId: 'tenant-1',
              assessmentId: 'assessment-1',
              studentId: 'student-1',
              score: 14.5,
              comment: 'Good',
              enteredBy: 'teacher-1',
              enteredAt: '2026-03-29T09:00:00Z',
              updatedAt: '2026-03-29T09:00:00Z',
            },
          ],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
          hasPrevious: false,
          hasNext: false,
          isEmpty: false,
        },
        message: '',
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
      canManageSelectedAssessment: true,
      canPublishSelectedAssessment: true,
      canReadReportCards: true,
      canGenerateReportCards: true,
      canPublishReportCards: true,
    }),
    bulkUpsertGrades: jest.fn().mockResolvedValue(true),
    publishAssessment: jest.fn().mockResolvedValue(true),
    setGradesPage: jest.fn(),
    resetActionState: jest.fn(),
  };

  beforeEach(async () => {
    facade.bulkUpsertGrades.mockClear();
    facade.publishAssessment.mockClear();
    facade.setGradesPage.mockReset();
    facade.resetActionState.mockReset();

    await TestBed.configureTestingModule({
      imports: [LearningGradeEntryPageComponent],
    })
      .overrideComponent(LearningGradeEntryPageComponent, {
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

  it('bulk saves the current grade table rows', async () => {
    const fixture = TestBed.createComponent(LearningGradeEntryPageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const inputs = fixture.nativeElement.querySelectorAll('input');
    (inputs[0] as HTMLInputElement).value = 'student-1';
    inputs[0].dispatchEvent(new Event('input'));
    (inputs[1] as HTMLInputElement).value = '16.50';
    inputs[1].dispatchEvent(new Event('input'));
    (inputs[2] as HTMLInputElement).value = 'Updated comment';
    inputs[2].dispatchEvent(new Event('input'));
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Save grades');
    await fixture.whenStable();

    expect(facade.bulkUpsertGrades).toHaveBeenCalledWith({
      grades: [
        {
          studentId: 'student-1',
          score: 16.5,
          comment: 'Updated comment',
        },
      ],
    });
  });

  it('opens publish confirmation and publishes the selected assessment', async () => {
    const fixture = TestBed.createComponent(LearningGradeEntryPageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Publish assessment');
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Confirm publish');
    await fixture.whenStable();

    expect(facade.publishAssessment).toHaveBeenCalled();
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
