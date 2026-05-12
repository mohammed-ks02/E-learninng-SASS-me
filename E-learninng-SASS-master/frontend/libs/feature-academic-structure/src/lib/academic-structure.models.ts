import {
  AcademicLevel,
  AcademicSubject,
  AcademicYear,
  ApiPageResult,
  ClassGroup,
  HeroMetric,
} from '@frontend/shared-models';

export type AcademicStructureViewId =
  | 'years'
  | 'levels'
  | 'classes'
  | 'subjects';

export type ResourceStateStatus =
  | 'idle'
  | 'loading'
  | 'ready'
  | 'empty'
  | 'error';

export interface PaginatedResourceState<T> {
  status: ResourceStateStatus;
  page: ApiPageResult<T> | null;
  message: string;
}

export interface ResourceActionState {
  status: 'idle' | 'submitting' | 'error';
  message: string;
}

export interface AcademicStructureSelectionOption {
  id: string;
  label: string;
  description: string;
}

export interface AcademicStructureVm {
  tenantLabel: string;
  readinessLabel: string;
  lastUpdatedLabel: string;
  metrics: readonly HeroMetric[];
  selectedAcademicYearId: string | null;
  selectedLevelId: string | null;
  academicYearOptions: readonly AcademicStructureSelectionOption[];
  levelOptions: readonly AcademicStructureSelectionOption[];
  academicYearsState: PaginatedResourceState<AcademicYear>;
  levelsState: PaginatedResourceState<AcademicLevel>;
  classesState: PaginatedResourceState<ClassGroup>;
  subjectsState: PaginatedResourceState<AcademicSubject>;
  academicYearCreateState: ResourceActionState;
  levelCreateState: ResourceActionState;
  classGroupCreateState: ResourceActionState;
  subjectCreateState: ResourceActionState;
}

export interface AcademicStructureTableColumn {
  id: string;
  label: string;
  align?: 'start' | 'end';
}

export interface AcademicStructureTableCell {
  value: string;
  tone?: 'default' | 'muted' | 'accent' | 'success' | 'warning';
}

export interface AcademicStructureTableRow {
  id: string;
  cells: readonly AcademicStructureTableCell[];
  detail?: string;
}
