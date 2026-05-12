import { ApiPageResult } from '@frontend/shared-models';

export const ADMISSION_STATUSES = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'APPROVED',
  'REJECTED',
  'WITHDRAWN',
] as const;

export type AdmissionStatus = (typeof ADMISSION_STATUSES)[number];
export type AdmissionStatusFilter = AdmissionStatus | 'ALL';
export type AdmissionSortOption =
  | 'submittedAt,desc'
  | 'submittedAt,asc'
  | 'updatedAt,desc'
  | 'status,asc';

export interface AdmissionRecord {
  id: string;
  tenantId: string;
  academicYearId: string;
  levelId: string;
  studentFirstName: string;
  studentLastName: string;
  studentBirthDate: string | null;
  parentId: string;
  status: AdmissionStatus;
  rejectionReason: string | null;
  submittedAt: string;
  reviewedAt: string | null;
  reviewedBy: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AdmissionDocumentRecord {
  id: string;
  tenantId: string;
  admissionId: string;
  documentType: string;
  mediaId: string;
  uploadedAt: string;
}

export interface ApprovedStudentRecord {
  id: string;
  tenantId: string;
  keycloakUserId: string | null;
  admissionId: string;
  firstName: string;
  lastName: string;
  birthDate: string | null;
  classGroupId: string | null;
  levelId: string;
  status: string;
  enrolledAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ApproveAdmissionPayload {
  keycloakUserId: string | null;
  classGroupId: string | null;
  medicalNotes: string | null;
}

export interface RejectAdmissionPayload {
  reason: string;
}

export interface AdmissionsListQuery {
  status: AdmissionStatusFilter;
  sort: AdmissionSortOption;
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

export interface AdmissionsVm {
  tenantLabel: string;
  readinessLabel: string;
  lastUpdatedLabel: string;
  query: AdmissionsListQuery;
  listState: PaginatedResourceState<AdmissionRecord>;
  detailState: ResourceState<AdmissionRecord>;
  documentsState: PaginatedResourceState<AdmissionDocumentRecord>;
  latestApprovedStudent: ApprovedStudentRecord | null;
  actionNotice: string;
  reviewState: ResourceActionState;
  approveState: ResourceActionState;
  rejectState: ResourceActionState;
  canReview: boolean;
  canApprove: boolean;
  canReject: boolean;
}
