import { StatusBadgeTone } from '@frontend/ui';
import {
  ADMISSION_STATUSES,
  AdmissionSortOption,
  AdmissionStatus,
  AdmissionStatusFilter,
  AdmissionsListQuery,
} from './admissions.models';

export interface AdmissionStatusOption {
  value: AdmissionStatusFilter;
  label: string;
}

export interface AdmissionSortSelection {
  value: AdmissionSortOption;
  label: string;
}

export const DEFAULT_ADMISSIONS_QUERY: AdmissionsListQuery = {
  status: 'ALL',
  sort: 'submittedAt,desc',
  page: 0,
  size: 10,
};

export const ADMISSION_STATUS_OPTIONS: readonly AdmissionStatusOption[] = [
  { value: 'ALL', label: 'All statuses' },
  { value: 'SUBMITTED', label: 'Submitted' },
  { value: 'UNDER_REVIEW', label: 'Under review' },
  { value: 'APPROVED', label: 'Approved' },
  { value: 'REJECTED', label: 'Rejected' },
  { value: 'WITHDRAWN', label: 'Withdrawn' },
] as const;

export const ADMISSION_SORT_OPTIONS: readonly AdmissionSortSelection[] = [
  { value: 'submittedAt,desc', label: 'Newest submissions' },
  { value: 'submittedAt,asc', label: 'Oldest submissions' },
  { value: 'updatedAt,desc', label: 'Recently updated' },
  { value: 'status,asc', label: 'Status A-Z' },
] as const;

export function normalizeAdmissionStatusFilter(
  value: string | null | undefined,
): AdmissionStatusFilter {
  if (!value || !value.trim()) {
    return 'ALL';
  }

  const normalized = value.trim().toUpperCase();

  return isAdmissionStatus(normalized) ? normalized : 'ALL';
}

export function normalizeAdmissionSortOption(
  value: string | null | undefined,
): AdmissionSortOption {
  const normalized = value?.trim();

  return ADMISSION_SORT_OPTIONS.some((option) => option.value === normalized)
    ? (normalized as AdmissionSortOption)
    : DEFAULT_ADMISSIONS_QUERY.sort;
}

export function normalizePageNumber(
  value: string | number | null | undefined,
): number {
  const parsedValue =
    typeof value === 'number' ? value : value ? Number.parseInt(value, 10) : 0;

  return Number.isFinite(parsedValue) && parsedValue >= 0
    ? Math.trunc(parsedValue)
    : 0;
}

export function sameAdmissionsQuery(
  left: AdmissionsListQuery,
  right: AdmissionsListQuery,
): boolean {
  return (
    left.status === right.status &&
    left.sort === right.sort &&
    left.page === right.page &&
    left.size === right.size
  );
}

export function admissionStatusLabel(status: AdmissionStatus): string {
  return status.toLowerCase().replace(/_/g, ' ').replace(/^\w/, (value) =>
    value.toUpperCase(),
  );
}

export function admissionStatusTone(status: AdmissionStatus): StatusBadgeTone {
  switch (status) {
    case 'SUBMITTED':
      return 'warning';
    case 'UNDER_REVIEW':
      return 'accent';
    case 'APPROVED':
      return 'success';
    case 'REJECTED':
      return 'danger';
    default:
      return 'neutral';
  }
}

export function canReviewAdmission(status: AdmissionStatus): boolean {
  return status === 'SUBMITTED';
}

export function canApproveAdmission(status: AdmissionStatus): boolean {
  return status === 'SUBMITTED' || status === 'UNDER_REVIEW';
}

export function canRejectAdmission(status: AdmissionStatus): boolean {
  return status === 'SUBMITTED' || status === 'UNDER_REVIEW';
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
    : 'Unknown';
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
    : 'Unavailable';
}

export function candidateFullName(
  firstName: string | null | undefined,
  lastName: string | null | undefined,
): string {
  return [firstName, lastName].filter(hasText).join(' ') || 'Unnamed candidate';
}

function isAdmissionStatus(value: string): value is AdmissionStatus {
  return (ADMISSION_STATUSES as readonly string[]).includes(value);
}

function hasText(value: string | null | undefined): value is string {
  return typeof value === 'string' && value.trim().length > 0;
}
