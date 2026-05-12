import { StatusBadgeTone } from '@frontend/ui';
import {
  LearningAssessmentRecord,
  LearningAssessmentsQuery,
  LearningReportCardsQuery,
  LearningWorkspaceView,
} from './learning.models';

export const DEFAULT_LEARNING_ASSESSMENTS_QUERY: LearningAssessmentsQuery = {
  classGroupId: null,
  page: 0,
  size: 10,
};

export const DEFAULT_LEARNING_REPORT_CARDS_QUERY: LearningReportCardsQuery = {
  studentId: null,
  page: 0,
  size: 10,
};

export const LEARNING_VIEWS: readonly LearningWorkspaceView[] = [
  'assessments',
  'grades',
  'report-cards',
] as const;

export function normalizeLearningView(
  value: string | null | undefined,
): LearningWorkspaceView | null {
  return LEARNING_VIEWS.includes(value as LearningWorkspaceView)
    ? (value as LearningWorkspaceView)
    : null;
}

export function normalizeLearningId(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizeLearningDate(
  value: string | null | undefined,
): string | null {
  if (typeof value !== 'string' || !value.trim()) {
    return null;
  }

  return /^\d{4}-\d{2}-\d{2}$/.test(value.trim()) ? value.trim() : null;
}

export function normalizeLearningQueryText(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizeLearningPageNumber(
  value: string | number | null | undefined,
): number {
  const parsedValue =
    typeof value === 'number'
      ? value
      : typeof value === 'string'
        ? Number.parseInt(value, 10)
        : 0;

  return Number.isFinite(parsedValue) && parsedValue >= 0
    ? Math.trunc(parsedValue)
    : 0;
}

export function sameLearningAssessmentsQuery(
  left: LearningAssessmentsQuery,
  right: LearningAssessmentsQuery,
): boolean {
  return (
    left.classGroupId === right.classGroupId &&
    left.page === right.page &&
    left.size === right.size
  );
}

export function sameLearningReportCardsQuery(
  left: LearningReportCardsQuery,
  right: LearningReportCardsQuery,
): boolean {
  return (
    left.studentId === right.studentId &&
    left.page === right.page &&
    left.size === right.size
  );
}

export function compactId(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  return value.length <= 10
    ? value
    : `${value.slice(0, 6)}...${value.slice(-4)}`;
}

export function formatDate(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? new Intl.DateTimeFormat('en-US', {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
      }).format(parsedDate)
    : value ?? 'Unknown';
}

export function formatDateTime(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? new Intl.DateTimeFormat('en-US', {
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      }).format(parsedDate)
    : value ?? 'Unavailable';
}

export function formatScore(value: number | null | undefined): string {
  if (typeof value !== 'number' || Number.isNaN(value)) {
    return '--';
  }

  return value.toFixed(2);
}

export function assessmentPublicationLabel(published: boolean): string {
  return published ? 'Published' : 'Draft';
}

export function assessmentPublicationTone(
  published: boolean,
): StatusBadgeTone {
  return published ? 'success' : 'accent';
}

export function reportCardPublicationLabel(published: boolean): string {
  return published ? 'Published' : 'Generated';
}

export function reportCardPublicationTone(
  published: boolean,
): StatusBadgeTone {
  return published ? 'success' : 'warning';
}

export function canTeacherManageAssessment(
  assessment: LearningAssessmentRecord | null,
  actorId: string | null,
  hasTeacherRole: boolean,
): boolean {
  return (
    !!assessment &&
    hasTeacherRole &&
    !!actorId &&
    assessment.teacherId === actorId
  );
}
