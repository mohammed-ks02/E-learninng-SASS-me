import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of } from 'rxjs';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { LearningApiService } from './learning.api.service';
import { LearningFacade } from './learning.facade';
import {
  BulkLearningGradesPayload,
  CreateLearningAssessmentPayload,
  GenerateLearningReportCardPayload,
  LearningAssessmentRecord,
  LearningGradeRecord,
  LearningReportCardRecord,
} from './learning.models';

function createReadySession(): AuthSessionSnapshot {
  return {
    appId: 'school',
    status: 'ready',
    isAuthenticated: true,
    actorId: 'teacher-1',
    accessToken: 'token',
    roles: ['TEACHER', 'SCHOOL_ADMIN'],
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

describe('LearningFacade', () => {
  const session = signal(createReadySession());
  const tenantId = signal('01ARZ3NDEKTSV4RRFFQ69G5FAV');
  const api = {
    listAssessments: jest.fn(),
    createAssessment: jest.fn(),
    listGrades: jest.fn(),
    bulkUpsertGrades: jest.fn(),
    publishAssessment: jest.fn(),
    listReportCards: jest.fn(),
    generateReportCard: jest.fn(),
    publishReportCard: jest.fn(),
    getReportCardPdf: jest.fn(),
  };

  let currentAssessment: LearningAssessmentRecord = {
    id: 'assessment-1',
    tenantId: tenantId(),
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
  };
  let grades: LearningGradeRecord[] = [
    {
      id: 'grade-1',
      tenantId: tenantId(),
      assessmentId: 'assessment-1',
      studentId: 'student-1',
      score: 14.5,
      comment: 'Good',
      enteredBy: 'teacher-1',
      enteredAt: '2026-03-29T09:00:00Z',
      updatedAt: '2026-03-29T09:00:00Z',
    },
  ];
  let reportCards: LearningReportCardRecord[] = [
    {
      id: 'report-card-1',
      tenantId: tenantId(),
      studentId: 'student-1',
      academicYearId: 'year-1',
      termId: null,
      overallAverage: 15.25,
      pdfMediaId: 'media-1',
      generatedAt: '2026-03-29T10:30:00Z',
      published: false,
      createdAt: '2026-03-29T10:30:00Z',
    },
  ];

  beforeEach(() => {
    session.set(createReadySession());
    currentAssessment = {
      id: 'assessment-1',
      tenantId: tenantId(),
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
    };
    grades = [
      {
        id: 'grade-1',
        tenantId: tenantId(),
        assessmentId: 'assessment-1',
        studentId: 'student-1',
        score: 14.5,
        comment: 'Good',
        enteredBy: 'teacher-1',
        enteredAt: '2026-03-29T09:00:00Z',
        updatedAt: '2026-03-29T09:00:00Z',
      },
    ];
    reportCards = [
      {
        id: 'report-card-1',
        tenantId: tenantId(),
        studentId: 'student-1',
        academicYearId: 'year-1',
        termId: null,
        overallAverage: 15.25,
        pdfMediaId: 'media-1',
        generatedAt: '2026-03-29T10:30:00Z',
        published: false,
        createdAt: '2026-03-29T10:30:00Z',
      },
    ];

    api.listAssessments.mockReset();
    api.createAssessment.mockReset();
    api.listGrades.mockReset();
    api.bulkUpsertGrades.mockReset();
    api.publishAssessment.mockReset();
    api.listReportCards.mockReset();
    api.generateReportCard.mockReset();
    api.publishReportCard.mockReset();
    api.getReportCardPdf.mockReset();

    api.listAssessments.mockImplementation(() =>
      of(createPageResult([currentAssessment])),
    );
    api.createAssessment.mockImplementation(
      (payload: CreateLearningAssessmentPayload) => {
      currentAssessment = {
        ...currentAssessment,
        id: 'assessment-2',
        classGroupId: payload.classGroupId,
        academicYearId: payload.academicYearId,
        subjectId: payload.subjectId,
        title: payload.title,
        assessmentDate: payload.assessmentDate,
        maxScore: payload.maxScore,
        coefficient: payload.coefficient,
      };

      return of(currentAssessment);
      },
    );
    api.listGrades.mockImplementation(() => of(createPageResult(grades, 0, 20)));
    api.bulkUpsertGrades.mockImplementation(
      (_assessmentId: string, payload: BulkLearningGradesPayload) => {
        grades = payload.grades.map((grade, index) => ({
          id: `grade-${index + 1}`,
          tenantId: tenantId(),
          assessmentId: currentAssessment.id,
          studentId: grade.studentId,
          score: grade.score,
          comment: grade.comment,
          enteredBy: 'teacher-1',
          enteredAt: '2026-03-29T09:10:00Z',
          updatedAt: '2026-03-29T09:10:00Z',
        }));

        return of(grades);
      },
    );
    api.publishAssessment.mockImplementation(() => {
      currentAssessment = {
        ...currentAssessment,
        published: true,
        publishedAt: '2026-03-29T09:30:00Z',
      };

      return of(currentAssessment);
    });
    api.listReportCards.mockImplementation(() =>
      of(createPageResult(reportCards)),
    );
    api.generateReportCard.mockImplementation(
      (payload: GenerateLearningReportCardPayload) => {
      const generatedReportCard = {
        id: 'report-card-2',
        tenantId: tenantId(),
        studentId: payload.studentId,
        academicYearId: payload.academicYearId,
        termId: payload.termId,
        overallAverage: 16.25,
        pdfMediaId: 'media-2',
        generatedAt: '2026-03-29T10:45:00Z',
        published: false,
        createdAt: '2026-03-29T10:45:00Z',
      };
      reportCards = [generatedReportCard, ...reportCards];

      return of(generatedReportCard);
      },
    );
    api.publishReportCard.mockImplementation((reportCardId) => {
      reportCards = reportCards.map((reportCard) =>
        reportCard.id === reportCardId
          ? {
              ...reportCard,
              published: true,
            }
          : reportCard,
      );

      return of(
        reportCards.find((reportCard) => reportCard.id === reportCardId) ??
          reportCards[0],
      );
    });
    api.getReportCardPdf.mockImplementation((reportCardId) =>
      of({
        reportCardId,
        mediaId: 'media-2',
        url: 'https://download/report-card.pdf',
        expiresAt: '2026-03-29T11:15:00Z',
      }),
    );

    TestBed.configureTestingModule({
      providers: [
        LearningFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: LearningApiService,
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

  it('loads assessment, grade, and report-card state once the class filter and assessment are selected', () => {
    const facade = TestBed.inject(LearningFacade);
    TestBed.flushEffects();

    facade.setAssessmentsQuery({
      classGroupId: 'class-1',
      page: 0,
      size: 10,
    });
    TestBed.flushEffects();

    facade.setAssessmentId('assessment-1');
    TestBed.flushEffects();

    expect(api.listAssessments).toHaveBeenCalledWith({
      classGroupId: 'class-1',
      page: 0,
      size: 10,
    });
    expect(api.listGrades).toHaveBeenCalledWith('assessment-1', 0, 20);
    expect(api.listReportCards).toHaveBeenCalledWith({
      studentId: null,
      page: 0,
      size: 10,
    });
    expect(facade.vm().selectedAssessment?.id).toBe('assessment-1');
    expect(facade.vm().gradesState.page?.content[0]?.studentId).toBe('student-1');
  });

  it('supports assessment creation, grade save, publish, report-card generation, publish, and PDF access', async () => {
    const facade = TestBed.inject(LearningFacade);
    TestBed.flushEffects();

    facade.setAssessmentsQuery({
      classGroupId: 'class-1',
      page: 0,
      size: 10,
    });
    TestBed.flushEffects();

    const createdAssessment = await facade.createAssessment({
      classGroupId: 'class-1',
      academicYearId: 'year-1',
      subjectId: 'subject-1',
      title: 'Final exam',
      assessmentDate: '2026-03-30',
      maxScore: 20,
      coefficient: 3,
    });
    TestBed.flushEffects();

    const gradesSaved = await facade.bulkUpsertGrades({
      grades: [
        {
          studentId: 'student-1',
          score: 16.5,
          comment: 'Updated',
        },
        {
          studentId: 'student-2',
          score: 18,
          comment: null,
        },
      ],
    });
    TestBed.flushEffects();

    const assessmentPublished = await facade.publishAssessment();
    TestBed.flushEffects();

    const generatedReportCard = await facade.generateReportCard({
      studentId: 'student-1',
      academicYearId: 'year-1',
      termId: null,
    });
    TestBed.flushEffects();

    const publishedReportCard = await facade.publishReportCard('report-card-2');
    TestBed.flushEffects();

    const pdfAccess = await facade.resolveReportCardPdf('report-card-2');

    expect(createdAssessment?.id).toBe('assessment-2');
    expect(gradesSaved).toBe(true);
    expect(assessmentPublished).toBe(true);
    expect(generatedReportCard?.id).toBe('report-card-2');
    expect(publishedReportCard?.published).toBe(true);
    expect(pdfAccess?.url).toContain('report-card.pdf');
    expect(api.bulkUpsertGrades).toHaveBeenCalledWith('assessment-2', {
      grades: [
        {
          studentId: 'student-1',
          score: 16.5,
          comment: 'Updated',
        },
        {
          studentId: 'student-2',
          score: 18,
          comment: null,
        },
      ],
    });
    expect(api.publishAssessment).toHaveBeenCalledWith('assessment-2');
    expect(api.generateReportCard).toHaveBeenCalledWith({
      studentId: 'student-1',
      academicYearId: 'year-1',
      termId: null,
    });
    expect(facade.vm().latestPdfAccess?.reportCardId).toBe('report-card-2');
    expect(facade.vm().actionNotice).toContain('PDF link resolved');
  });
});
