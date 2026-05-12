import { isPlatformBrowser } from '@angular/common';
import {
  PLATFORM_ID,
  computed,
  effect,
  inject,
  Injectable,
  signal,
  untracked,
} from '@angular/core';
import { ApiRequestError, mapUnknownError } from '@frontend/api-client';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { ApiPageResult } from '@frontend/shared-models';
import { firstValueFrom } from 'rxjs';
import { LearningApiService } from './learning.api.service';
import {
  BulkLearningGradesPayload,
  CreateLearningAssessmentPayload,
  GenerateLearningReportCardPayload,
  LearningAssessmentRecord,
  LearningGradeRecord,
  LearningReportCardPdfAccess,
  LearningReportCardRecord,
  LearningAssessmentsQuery,
  LearningReportCardsQuery,
  LearningVm,
  PaginatedResourceState,
  ResourceActionState,
} from './learning.models';
import {
  DEFAULT_LEARNING_ASSESSMENTS_QUERY,
  DEFAULT_LEARNING_REPORT_CARDS_QUERY,
  canTeacherManageAssessment,
  compactId,
  sameLearningAssessmentsQuery,
  sameLearningReportCardsQuery,
} from './learning.utils';

const GRADES_PAGE_SIZE = 20;
const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class LearningFacade {
  private readonly api = inject(LearningApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly assessmentsQuery = signal<LearningAssessmentsQuery>(
    DEFAULT_LEARNING_ASSESSMENTS_QUERY,
  );
  private readonly reportCardsQuery = signal<LearningReportCardsQuery>(
    DEFAULT_LEARNING_REPORT_CARDS_QUERY,
  );
  private readonly selectedAssessmentId = signal<string | null>(null);
  private readonly selectedAssessmentSnapshot =
    signal<LearningAssessmentRecord | null>(null);
  private readonly gradesPage = signal(0);

  private readonly assessmentsReload = signal(0);
  private readonly gradesReload = signal(0);
  private readonly reportCardsReload = signal(0);
  private readonly lastUpdatedAt = signal<Date | null>(null);
  private readonly actionNotice = signal('');
  private readonly latestPdfAccess =
    signal<LearningReportCardPdfAccess | null>(null);

  private readonly assessmentsState = signal<
    PaginatedResourceState<LearningAssessmentRecord>
  >(
    createIdlePaginatedState(
      'Enter one class group ID to load assessment history.',
    ),
  );
  private readonly gradesState = signal<PaginatedResourceState<LearningGradeRecord>>(
    createIdlePaginatedState('Select one assessment to load grade rows.'),
  );
  private readonly reportCardsState = signal<
    PaginatedResourceState<LearningReportCardRecord>
  >(
    createIdlePaginatedState(
      'Report cards load after the browser session resolves the tenant context.',
    ),
  );

  private readonly createAssessmentState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly saveGradesState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly publishAssessmentState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly generateReportCardState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly publishReportCardState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly pdfState = signal<ResourceActionState>(createIdleActionState());

  readonly vm = computed<LearningVm>(() => {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();
    const selectedAssessment =
      this.assessmentsState()
        .page?.content.find(
          (candidate) => candidate.id === this.selectedAssessmentId(),
        ) ?? this.selectedAssessmentSnapshot();
    const hasTeacherRole = session.roles.includes('TEACHER');
    const hasSchoolAdminRole = session.roles.includes('SCHOOL_ADMIN');
    const hasDirectionRole = session.roles.includes('DIRECTION');
    const canReadAssessments = hasTeacherRole || hasSchoolAdminRole;
    const canManageSelectedAssessment = canTeacherManageAssessment(
      selectedAssessment,
      session.actorId,
      hasTeacherRole,
    );
    const canReadReportCards =
      hasTeacherRole || hasSchoolAdminRole || hasDirectionRole;

    return {
      tenantLabel: tenantId ? `Tenant ${compactId(tenantId)}` : 'Tenant pending',
      readinessLabel: this.browser
        ? tenantId
          ? 'Live learning service'
          : 'Tenant context required'
        : 'Awaiting browser hydration',
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first sync'
          : 'Loads after browser hydration',
      roleLabel:
        session.roles.length > 0 ? session.roles.join(', ') : 'No active role',
      actorLabel: session.actorId ? compactId(session.actorId) : 'Actor pending',
      actorId: session.actorId,
      assessmentsQuery: this.assessmentsQuery(),
      reportCardsQuery: this.reportCardsQuery(),
      selectedAssessmentId: this.selectedAssessmentId(),
      selectedAssessment,
      assessmentsState: this.assessmentsState(),
      gradesState: this.gradesState(),
      reportCardsState: this.reportCardsState(),
      latestPdfAccess: this.latestPdfAccess(),
      createAssessmentState: this.createAssessmentState(),
      saveGradesState: this.saveGradesState(),
      publishAssessmentState: this.publishAssessmentState(),
      generateReportCardState: this.generateReportCardState(),
      publishReportCardState: this.publishReportCardState(),
      pdfState: this.pdfState(),
      actionNotice: this.actionNotice(),
      hasTeacherRole,
      hasSchoolAdminRole,
      hasDirectionRole,
      canReadAssessments,
      canCreateAssessment: hasTeacherRole,
      canManageSelectedAssessment,
      canPublishSelectedAssessment:
        canManageSelectedAssessment && !selectedAssessment?.published,
      canReadReportCards,
      canGenerateReportCards: hasSchoolAdminRole || hasDirectionRole,
      canPublishReportCards: hasSchoolAdminRole || hasDirectionRole,
    };
  });

  constructor() {
    this.initializeAssessmentsEffect();
    this.initializeGradesEffect();
    this.initializeReportCardsEffect();
  }

  setAssessmentsQuery(nextQuery: LearningAssessmentsQuery): void {
    if (sameLearningAssessmentsQuery(this.assessmentsQuery(), nextQuery)) {
      return;
    }

    this.assessmentsQuery.set(nextQuery);
  }

  setReportCardsQuery(nextQuery: LearningReportCardsQuery): void {
    if (sameLearningReportCardsQuery(this.reportCardsQuery(), nextQuery)) {
      return;
    }

    this.reportCardsQuery.set(nextQuery);
  }

  setAssessmentId(assessmentId: string | null): void {
    const normalizedAssessmentId = normalizeId(assessmentId);

    if (normalizedAssessmentId === this.selectedAssessmentId()) {
      return;
    }

    this.selectedAssessmentId.set(normalizedAssessmentId);
    this.gradesPage.set(0);
    this.actionNotice.set('');
    this.resetActionState('saveGrades');
    this.resetActionState('publishAssessment');

    if (!normalizedAssessmentId) {
      this.selectedAssessmentSnapshot.set(null);
      return;
    }

    if (this.selectedAssessmentSnapshot()?.id !== normalizedAssessmentId) {
      this.selectedAssessmentSnapshot.set(null);
    }
  }

  selectAssessment(assessment: LearningAssessmentRecord | null): void {
    this.selectedAssessmentSnapshot.set(assessment);
    this.setAssessmentId(assessment?.id ?? null);
  }

  setGradesPage(page: number): void {
    this.gradesPage.set(Math.max(0, Math.trunc(page)));
  }

  refreshAssessments(): void {
    this.assessmentsReload.update((value) => value + 1);
  }

  refreshSelectedAssessmentContext(): void {
    this.gradesReload.update((value) => value + 1);
  }

  refreshReportCards(): void {
    this.reportCardsReload.update((value) => value + 1);
  }

  resetActionState(
    action:
      | 'createAssessment'
      | 'saveGrades'
      | 'publishAssessment'
      | 'generateReportCard'
      | 'publishReportCard'
      | 'pdf',
  ): void {
    switch (action) {
      case 'createAssessment':
        this.createAssessmentState.set(createIdleActionState());
        return;
      case 'saveGrades':
        this.saveGradesState.set(createIdleActionState());
        return;
      case 'publishAssessment':
        this.publishAssessmentState.set(createIdleActionState());
        return;
      case 'generateReportCard':
        this.generateReportCardState.set(createIdleActionState());
        return;
      case 'publishReportCard':
        this.publishReportCardState.set(createIdleActionState());
        return;
      case 'pdf':
        this.pdfState.set(createIdleActionState());
        return;
    }
  }

  async createAssessment(
    payload: CreateLearningAssessmentPayload,
  ): Promise<LearningAssessmentRecord | null> {
    if (!this.vm().canCreateAssessment) {
      this.createAssessmentState.set(
        createErrorActionState('Only teachers can create assessments.'),
      );
      return null;
    }

    this.actionNotice.set('');
    this.createAssessmentState.set(createSubmittingActionState());

    try {
      const assessment = await firstValueFrom(this.api.createAssessment(payload));

      this.createAssessmentState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.selectedAssessmentSnapshot.set(assessment);
      this.selectedAssessmentId.set(assessment.id);
      this.gradesPage.set(0);
      this.actionNotice.set(
        'Assessment created. Grade entry is ready for the selected assessment.',
      );
      this.assessmentsReload.update((value) => value + 1);
      return assessment;
    } catch (error) {
      this.createAssessmentState.set(
        createErrorActionState(
          formatLearningError(error, 'Assessment creation failed.'),
        ),
      );
      return null;
    }
  }

  async bulkUpsertGrades(payload: BulkLearningGradesPayload): Promise<boolean> {
    const selectedAssessment = this.vm().selectedAssessment;

    if (!selectedAssessment) {
      this.saveGradesState.set(
        createErrorActionState('Select an assessment before saving grades.'),
      );
      return false;
    }

    if (!this.vm().canManageSelectedAssessment) {
      this.saveGradesState.set(
        createErrorActionState(
          'Only the owning teacher can edit grades for this assessment.',
        ),
      );
      return false;
    }

    this.actionNotice.set('');
    this.saveGradesState.set(createSubmittingActionState());

    try {
      const grades = await firstValueFrom(
        this.api.bulkUpsertGrades(selectedAssessment.id, payload),
      );

      this.saveGradesState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set(
        `Saved ${grades.length} grade row${grades.length === 1 ? '' : 's'}.`,
      );
      this.gradesReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.saveGradesState.set(
        createErrorActionState(
          formatLearningError(error, 'Bulk grade save failed.'),
        ),
      );
      return false;
    }
  }

  async publishAssessment(): Promise<boolean> {
    const selectedAssessment = this.vm().selectedAssessment;

    if (!selectedAssessment) {
      this.publishAssessmentState.set(
        createErrorActionState('Select an assessment before publishing it.'),
      );
      return false;
    }

    if (!this.vm().canPublishSelectedAssessment) {
      this.publishAssessmentState.set(
        createErrorActionState(
          'Only the owning teacher can publish a draft assessment.',
        ),
      );
      return false;
    }

    this.actionNotice.set('');
    this.publishAssessmentState.set(createSubmittingActionState());

    try {
      const assessment = await firstValueFrom(
        this.api.publishAssessment(selectedAssessment.id),
      );

      this.publishAssessmentState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.selectedAssessmentSnapshot.set(assessment);
      this.actionNotice.set('Assessment published.');
      this.assessmentsReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.publishAssessmentState.set(
        createErrorActionState(
          formatLearningError(error, 'Assessment publish failed.'),
        ),
      );
      return false;
    }
  }

  async generateReportCard(
    payload: GenerateLearningReportCardPayload,
  ): Promise<LearningReportCardRecord | null> {
    if (!this.vm().canGenerateReportCards) {
      this.generateReportCardState.set(
        createErrorActionState(
          'Only school admin and direction can generate report cards.',
        ),
      );
      return null;
    }

    this.actionNotice.set('');
    this.latestPdfAccess.set(null);
    this.generateReportCardState.set(createSubmittingActionState());

    try {
      const reportCard = await firstValueFrom(this.api.generateReportCard(payload));

      this.generateReportCardState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set('Report card generated and added to the queue.');
      this.reportCardsReload.update((value) => value + 1);
      return reportCard;
    } catch (error) {
      this.generateReportCardState.set(
        createErrorActionState(
          formatLearningError(error, 'Report card generation failed.'),
        ),
      );
      return null;
    }
  }

  async publishReportCard(
    reportCardId: string,
  ): Promise<LearningReportCardRecord | null> {
    if (!this.vm().canPublishReportCards) {
      this.publishReportCardState.set(
        createErrorActionState(
          'Only school admin and direction can publish report cards.',
        ),
      );
      return null;
    }

    this.actionNotice.set('');
    this.publishReportCardState.set(createSubmittingActionState());

    try {
      const reportCard = await firstValueFrom(
        this.api.publishReportCard(reportCardId),
      );

      this.publishReportCardState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set('Report card published.');
      this.reportCardsReload.update((value) => value + 1);
      return reportCard;
    } catch (error) {
      this.publishReportCardState.set(
        createErrorActionState(
          formatLearningError(error, 'Report card publish failed.'),
        ),
      );
      return null;
    }
  }

  async resolveReportCardPdf(
    reportCardId: string,
  ): Promise<LearningReportCardPdfAccess | null> {
    if (!this.vm().canReadReportCards) {
      this.pdfState.set(
        createErrorActionState('The current role cannot access report-card PDFs.'),
      );
      return null;
    }

    this.actionNotice.set('');
    this.latestPdfAccess.set(null);
    this.pdfState.set(createSubmittingActionState());

    try {
      const pdfAccess = await firstValueFrom(this.api.getReportCardPdf(reportCardId));

      this.pdfState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.latestPdfAccess.set(pdfAccess);
      this.actionNotice.set('Report-card PDF link resolved.');
      return pdfAccess;
    } catch (error) {
      this.pdfState.set(
        createErrorActionState(
          formatLearningError(error, 'Report-card PDF access failed.'),
        ),
      );
      return null;
    }
  }

  private initializeAssessmentsEffect(): void {
    effect((onCleanup) => {
      const currentQuery = this.assessmentsQuery();
      this.assessmentsReload();
      const session = this.authSession.session();
      const canReadAssessments =
        session.roles.includes('TEACHER') ||
        session.roles.includes('SCHOOL_ADMIN');

      const gatingState = this.resolveBasePaginatedGatingState<
        LearningAssessmentRecord
      >(
        'Assessments load after browser hydration.',
        'Assessments require a signed-in school session.',
        'Assessments require a tenant-scoped session.',
      );

      if (gatingState) {
        this.assessmentsState.set(gatingState);
        return;
      }

      if (!canReadAssessments) {
        this.assessmentsState.set(
          createIdlePaginatedState(
            'Assessment history is available to TEACHER and SCHOOL_ADMIN roles only.',
          ),
        );
        return;
      }

      if (!currentQuery.classGroupId) {
        this.assessmentsState.set(
          createIdlePaginatedState(
            'Enter one class group ID to load assessment history.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.assessmentsState().page);
      this.assessmentsState.set(
        createLoadingPaginatedState(currentPage, 'Assessments are loading.'),
      );

      const subscription = this.api.listAssessments(currentQuery).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          const selectedAssessmentId = this.selectedAssessmentId();
          const selectedAssessment = pageResult.content.find(
            (candidate) => candidate.id === selectedAssessmentId,
          );

          if (selectedAssessment) {
            this.selectedAssessmentSnapshot.set(selectedAssessment);
          }

          this.assessmentsState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  'No assessments match the current class filter.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.assessmentsState.set(
            createErrorPaginatedState(
              this.assessmentsState().page,
              'Assessments could not be loaded from the learning service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeGradesEffect(): void {
    effect((onCleanup) => {
      const assessmentId = this.selectedAssessmentId();
      const page = this.gradesPage();
      this.gradesReload();
      const session = this.authSession.session();
      const canReadAssessments =
        session.roles.includes('TEACHER') ||
        session.roles.includes('SCHOOL_ADMIN');

      const gatingState = this.resolveBasePaginatedGatingState<LearningGradeRecord>(
        'Grades load after browser hydration.',
        'Grades require a signed-in school session.',
        'Grades require a tenant-scoped session.',
      );

      if (gatingState) {
        this.gradesState.set(gatingState);
        return;
      }

      if (!canReadAssessments) {
        this.gradesState.set(
          createIdlePaginatedState(
            'Grade rows are available to TEACHER and SCHOOL_ADMIN roles only.',
          ),
        );
        return;
      }

      if (!assessmentId) {
        this.gradesState.set(
          createIdlePaginatedState('Select one assessment to load grade rows.'),
        );
        return;
      }

      const currentPage = untracked(() => this.gradesState().page);
      this.gradesState.set(
        createLoadingPaginatedState(currentPage, 'Grade rows are loading.'),
      );

      const subscription = this.api
        .listGrades(assessmentId, page, GRADES_PAGE_SIZE)
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.gradesState.set(
              pageResult.isEmpty
                ? createEmptyPaginatedState(
                    pageResult,
                    'No grades have been saved for this assessment yet.',
                  )
                : createReadyPaginatedState(pageResult),
            );
          },
          error: (error) => {
            this.gradesState.set(
              createErrorPaginatedState(
                this.gradesState().page,
                'Grades could not be loaded from the learning service.',
                error,
              ),
            );
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeReportCardsEffect(): void {
    effect((onCleanup) => {
      const currentQuery = this.reportCardsQuery();
      this.reportCardsReload();
      const session = this.authSession.session();
      const canReadReportCards =
        session.roles.includes('TEACHER') ||
        session.roles.includes('SCHOOL_ADMIN') ||
        session.roles.includes('DIRECTION');

      const gatingState = this.resolveBasePaginatedGatingState<
        LearningReportCardRecord
      >(
        'Report cards load after browser hydration.',
        'Report cards require a signed-in school session.',
        'Report cards require a tenant-scoped session.',
      );

      if (gatingState) {
        this.reportCardsState.set(gatingState);
        return;
      }

      if (!canReadReportCards) {
        this.reportCardsState.set(
          createIdlePaginatedState(
            'Report cards are available to TEACHER, SCHOOL_ADMIN, and DIRECTION roles only.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.reportCardsState().page);
      this.reportCardsState.set(
        createLoadingPaginatedState(currentPage, 'Report cards are loading.'),
      );

      const subscription = this.api.listReportCards(currentQuery).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          this.reportCardsState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  'No report cards match the current filter.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.reportCardsState.set(
            createErrorPaginatedState(
              this.reportCardsState().page,
              'Report cards could not be loaded from the learning service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private resolveBasePaginatedGatingState<T>(
    browserMessage: string,
    sessionMessage: string,
    tenantMessage: string,
  ): PaginatedResourceState<T> | null {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();

    if (!this.browser) {
      return createIdlePaginatedState(browserMessage);
    }

    if (session.status !== 'ready' || !session.isAuthenticated) {
      return createIdlePaginatedState(sessionMessage);
    }

    if (!tenantId) {
      return createIdlePaginatedState(tenantMessage);
    }

    return null;
  }
}

function createIdlePaginatedState<T>(message = ''): PaginatedResourceState<T> {
  return {
    status: 'idle',
    page: null,
    message,
  };
}

function createLoadingPaginatedState<T>(
  page: ApiPageResult<T> | null,
  message: string,
): PaginatedResourceState<T> {
  return {
    status: 'loading',
    page,
    message,
  };
}

function createReadyPaginatedState<T>(
  page: ApiPageResult<T>,
): PaginatedResourceState<T> {
  return {
    status: 'ready',
    page,
    message: '',
  };
}

function createEmptyPaginatedState<T>(
  page: ApiPageResult<T>,
  message: string,
): PaginatedResourceState<T>;
function createEmptyPaginatedState<T>(
  page: ApiPageResult<T> | null,
  message: string,
): PaginatedResourceState<T>;
function createEmptyPaginatedState<T>(
  page: ApiPageResult<T> | null,
  message: string,
): PaginatedResourceState<T> {
  return {
    status: 'empty',
    page,
    message,
  };
}

function createErrorPaginatedState<T>(
  page: ApiPageResult<T> | null,
  fallbackMessage: string,
  error: unknown,
): PaginatedResourceState<T> {
  return {
    status: 'error',
    page,
    message: formatLearningError(error, fallbackMessage),
  };
}

function createIdleActionState(): ResourceActionState {
  return {
    status: 'idle',
    message: '',
  };
}

function createSubmittingActionState(): ResourceActionState {
  return {
    status: 'submitting',
    message: '',
  };
}

function createErrorActionState(message: string): ResourceActionState {
  return {
    status: 'error',
    message,
  };
}

function normalizeId(value: string | null | undefined): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

function formatLearningError(
  error: unknown,
  fallbackMessage: string,
): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The learning gateway is currently unreachable.';
    }

    if (normalizedError.validationErrors.length > 0) {
      return normalizedError.validationErrors
        .map((validationError) => validationError.message)
        .join(' ');
    }

    return normalizedError.message;
  }

  return fallbackMessage;
}
