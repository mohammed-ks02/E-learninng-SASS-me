import { ApiPageResult } from '@frontend/shared-models';

export type LearningWorkspaceView = 'assessments' | 'grades' | 'report-cards';

export interface LearningAssessmentRecord {
  id: string;
  tenantId: string;
  academicYearId: string;
  classGroupId: string;
  subjectId: string;
  teacherId: string;
  title: string;
  assessmentDate: string;
  maxScore: number;
  coefficient: number;
  published: boolean;
  publishedAt: string | null;
  createdAt: string;
}

export interface LearningGradeRecord {
  id: string;
  tenantId: string;
  assessmentId: string;
  studentId: string;
  score: number;
  comment: string | null;
  enteredBy: string;
  enteredAt: string;
  updatedAt: string;
}

export interface LearningReportCardRecord {
  id: string;
  tenantId: string;
  studentId: string;
  academicYearId: string;
  termId: string | null;
  overallAverage: number | null;
  pdfMediaId: string | null;
  generatedAt: string | null;
  published: boolean;
  createdAt: string;
}

export interface LearningReportCardPdfAccess {
  reportCardId: string;
  mediaId: string;
  url: string;
  expiresAt: string;
}

export interface CreateLearningAssessmentPayload {
  classGroupId: string;
  academicYearId: string;
  subjectId: string;
  title: string;
  assessmentDate: string;
  maxScore: number;
  coefficient: number;
}

export interface LearningGradeEntryPayload {
  studentId: string;
  score: number;
  comment: string | null;
}

export interface BulkLearningGradesPayload {
  grades: readonly LearningGradeEntryPayload[];
}

export interface GenerateLearningReportCardPayload {
  studentId: string;
  academicYearId: string;
  termId: string | null;
}

export interface LearningAssessmentsQuery {
  classGroupId: string | null;
  page: number;
  size: number;
}

export interface LearningReportCardsQuery {
  studentId: string | null;
  page: number;
  size: number;
}

export type ResourceStateStatus =
  | 'idle'
  | 'loading'
  | 'ready'
  | 'empty'
  | 'error';

export interface ResourceState<T> {
  status: ResourceStateStatus;
  data: T | null;
  message: string;
}

export interface PaginatedResourceState<T> {
  status: ResourceStateStatus;
  page: ApiPageResult<T> | null;
  message: string;
}

export interface ResourceActionState {
  status: 'idle' | 'submitting' | 'error';
  message: string;
}

export interface LearningVm {
  tenantLabel: string;
  readinessLabel: string;
  lastUpdatedLabel: string;
  roleLabel: string;
  actorLabel: string;
  actorId: string | null;
  assessmentsQuery: LearningAssessmentsQuery;
  reportCardsQuery: LearningReportCardsQuery;
  selectedAssessmentId: string | null;
  selectedAssessment: LearningAssessmentRecord | null;
  assessmentsState: PaginatedResourceState<LearningAssessmentRecord>;
  gradesState: PaginatedResourceState<LearningGradeRecord>;
  reportCardsState: PaginatedResourceState<LearningReportCardRecord>;
  latestPdfAccess: LearningReportCardPdfAccess | null;
  createAssessmentState: ResourceActionState;
  saveGradesState: ResourceActionState;
  publishAssessmentState: ResourceActionState;
  generateReportCardState: ResourceActionState;
  publishReportCardState: ResourceActionState;
  pdfState: ResourceActionState;
  actionNotice: string;
  hasTeacherRole: boolean;
  hasSchoolAdminRole: boolean;
  hasDirectionRole: boolean;
  canReadAssessments: boolean;
  canCreateAssessment: boolean;
  canManageSelectedAssessment: boolean;
  canPublishSelectedAssessment: boolean;
  canReadReportCards: boolean;
  canGenerateReportCards: boolean;
  canPublishReportCards: boolean;
}
