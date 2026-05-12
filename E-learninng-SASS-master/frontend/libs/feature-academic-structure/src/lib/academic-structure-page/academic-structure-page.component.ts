import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import {
  AcademicSubject,
  ClassGroup,
  CreateAcademicLevelRequest,
  CreateAcademicSubjectRequest,
  CreateAcademicYearRequest,
  CreateClassGroupRequest,
} from '@frontend/shared-models';
import {
  DrawerPanelComponent,
  SegmentedTabItem,
  SegmentedTabsComponent,
  StatCardComponent,
  StatusBadgeComponent,
} from '@frontend/ui';
import { map } from 'rxjs';
import {
  AcademicStructureTableCell,
  AcademicStructureTableColumn,
  AcademicStructureTableRow,
  AcademicStructureViewId,
} from '../academic-structure.models';
import { AcademicStructureFacade } from '../academic-structure.facade';
import { AcademicStructureTableComponent } from '../academic-structure-table/academic-structure-table.component';
import { AcademicYearFormComponent } from '../forms/academic-year-form/academic-year-form.component';
import { ClassGroupFormComponent } from '../forms/class-group-form/class-group-form.component';
import { LevelFormComponent } from '../forms/level-form/level-form.component';
import { SubjectFormComponent } from '../forms/subject-form/subject-form.component';

const DATE_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  year: 'numeric',
});
const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});
const YEARS_COLUMNS: readonly AcademicStructureTableColumn[] = [
  { id: 'name', label: 'Academic year' },
  { id: 'window', label: 'Window' },
  { id: 'status', label: 'Status' },
  { id: 'createdAt', label: 'Created' },
];
const LEVELS_COLUMNS: readonly AcademicStructureTableColumn[] = [
  { id: 'name', label: 'Level' },
  { id: 'orderIndex', label: 'Order', align: 'end' },
  { id: 'createdAt', label: 'Created' },
];
const CLASSES_COLUMNS: readonly AcademicStructureTableColumn[] = [
  { id: 'name', label: 'Class group' },
  { id: 'capacity', label: 'Capacity', align: 'end' },
  { id: 'room', label: 'Room' },
  { id: 'createdAt', label: 'Created' },
];
const SUBJECTS_COLUMNS: readonly AcademicStructureTableColumn[] = [
  { id: 'name', label: 'Subject' },
  { id: 'code', label: 'Code' },
  { id: 'coefficient', label: 'Coefficient', align: 'end' },
  { id: 'createdAt', label: 'Created' },
];

@Component({
  selector: 'lib-academic-structure-page',
  imports: [
    AcademicStructureTableComponent,
    AcademicYearFormComponent,
    ClassGroupFormComponent,
    DrawerPanelComponent,
    LevelFormComponent,
    SegmentedTabsComponent,
    StatCardComponent,
    StatusBadgeComponent,
    SubjectFormComponent,
  ],
  providers: [AcademicStructureFacade],
  templateUrl: './academic-structure-page.component.html',
  styleUrl: './academic-structure-page.component.css',
})
export class AcademicStructurePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(AcademicStructureFacade);
  private readonly drawerView = signal<AcademicStructureViewId | null>(null);
  private readonly activeViewParam = toSignal(
    this.route.queryParamMap.pipe(
      map((queryParams) => normalizeView(queryParams.get('view'))),
    ),
    {
      initialValue: 'years' as const,
    },
  );

  readonly vm = this.facade.vm;
  readonly activeView = computed(() => this.activeViewParam());
  readonly activeDrawer = this.drawerView.asReadonly();
  readonly activeTabLabel = computed(
    () => this.tabs().find((tab) => tab.id === this.activeView())?.label ?? '',
  );

  readonly tabs = computed<readonly SegmentedTabItem[]>(() => [
    {
      id: 'years',
      label: 'Academic years',
      badge: countBadge(this.vm().academicYearsState.page?.totalElements),
      description: 'School-year windows managed by tenant-service.',
    },
    {
      id: 'levels',
      label: 'Levels',
      badge: countBadge(this.vm().levelsState.page?.totalElements),
      description: 'Ordered levels for the selected academic year.',
    },
    {
      id: 'classes',
      label: 'Classes',
      badge: countBadge(this.vm().classesState.page?.totalElements),
      description: 'Class groups attached to the selected level.',
    },
    {
      id: 'subjects',
      label: 'Subjects',
      badge: countBadge(this.vm().subjectsState.page?.totalElements),
      description: 'Subjects exposed under the selected academic year.',
    },
  ]);

  readonly selectedAcademicYearName = computed(
    () =>
      this.vm().academicYearOptions.find(
        (option) => option.id === this.vm().selectedAcademicYearId,
      )?.label ?? 'No academic year selected',
  );

  readonly selectedLevelName = computed(
    () =>
      this.vm().levelOptions.find(
        (option) => option.id === this.vm().selectedLevelId,
      )?.label ?? 'No level selected',
  );

  readonly createButtonLabel = computed(() =>
    `Create ${singularLabel(this.activeView())}`,
  );

  readonly canCreateActiveView = computed(() => {
    switch (this.activeView()) {
      case 'years':
        return true;
      case 'levels':
      case 'subjects':
        return !!this.vm().selectedAcademicYearId;
      case 'classes':
        return !!this.vm().selectedLevelId;
    }
  });

  readonly activeViewHeading = computed(() =>
    viewHeading(this.activeView(), this.selectedAcademicYearName(), this.selectedLevelName()),
  );

  readonly drawerTitle = computed(() =>
    this.activeDrawer()
      ? `Create ${singularLabel(this.activeDrawer() as AcademicStructureViewId)}`
      : '',
  );

  readonly drawerSummary = computed(() =>
    drawerSummary(
      this.activeDrawer(),
      this.selectedAcademicYearName(),
      this.selectedLevelName(),
    ),
  );

  readonly academicYearRows = computed(() =>
    (this.vm().academicYearsState.page?.content ?? []).map((academicYear) => ({
      id: academicYear.id,
      cells: [
        {
          value: academicYear.name,
          tone: academicYear.active ? 'accent' : 'default',
        },
        {
          value: `${formatDate(academicYear.startDate)} to ${formatDate(academicYear.endDate)}`,
          tone: 'muted',
        },
        {
          value: academicYear.active ? 'Active' : 'Archived',
          tone: academicYear.active ? 'success' : 'muted',
        },
        {
          value: formatDateTime(academicYear.createdAt),
          tone: 'muted',
        },
      ] satisfies readonly AcademicStructureTableCell[],
      detail: academicYear.active
        ? 'Current active academic year used as the default school context.'
        : 'Available as a historical or upcoming academic window.',
    })),
  );

  readonly levelRows = computed(() =>
    (this.vm().levelsState.page?.content ?? []).map((level) => ({
      id: level.id,
      cells: [
        {
          value: level.name,
        },
        {
          value: `${level.orderIndex}`,
          tone: 'accent',
        },
        {
          value: formatDateTime(level.createdAt),
          tone: 'muted',
        },
      ] satisfies readonly AcademicStructureTableCell[],
      detail: `Available inside ${this.selectedAcademicYearName()}.`,
    })),
  );

  readonly classGroupRows = computed(() =>
    (this.vm().classesState.page?.content ?? []).map((classGroup) =>
      mapClassGroupRow(classGroup),
    ),
  );

  readonly subjectRows = computed(() =>
    (this.vm().subjectsState.page?.content ?? []).map((subject) =>
      mapSubjectRow(subject),
    ),
  );

  protected readonly yearsColumns = YEARS_COLUMNS;
  protected readonly levelsColumns = LEVELS_COLUMNS;
  protected readonly classesColumns = CLASSES_COLUMNS;
  protected readonly subjectsColumns = SUBJECTS_COLUMNS;

  protected async changeView(view: string): Promise<void> {
    const nextView = normalizeView(view);
    this.closeDrawer();
    await this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: nextView === 'years' ? null : nextView,
      },
      queryParamsHandling: 'merge',
    });
  }

  protected refresh(): void {
    this.facade.refreshAll();
  }

  protected selectAcademicYear(event: Event): void {
    const target = event.target as HTMLSelectElement;

    this.facade.selectAcademicYear(target.value || null);
  }

  protected selectLevel(event: Event): void {
    const target = event.target as HTMLSelectElement;

    this.facade.selectLevel(target.value || null);
  }

  protected openCreateDrawer(): void {
    const activeView = this.activeView();

    if (!this.canCreateActiveView()) {
      return;
    }

    this.facade.resetCreateState(activeView);
    this.drawerView.set(activeView);
  }

  protected closeDrawer(): void {
    const activeDrawer = this.activeDrawer();

    if (activeDrawer) {
      this.facade.resetCreateState(activeDrawer);
    }

    this.drawerView.set(null);
  }

  protected setAcademicYearsPage(page: number): void {
    this.facade.setAcademicYearsPage(page);
  }

  protected setLevelsPage(page: number): void {
    this.facade.setLevelsPage(page);
  }

  protected setClassGroupsPage(page: number): void {
    this.facade.setClassGroupsPage(page);
  }

  protected setSubjectsPage(page: number): void {
    this.facade.setSubjectsPage(page);
  }

  protected focusAcademicYear(academicYearId: string): void {
    this.facade.selectAcademicYear(academicYearId);
  }

  protected focusLevel(levelId: string): void {
    this.facade.selectLevel(levelId);
  }

  protected async createAcademicYear(
    request: CreateAcademicYearRequest,
  ): Promise<void> {
    if (await this.facade.createAcademicYear(request)) {
      this.closeDrawer();
    }
  }

  protected async createLevel(request: CreateAcademicLevelRequest): Promise<void> {
    if (await this.facade.createLevel(request)) {
      this.closeDrawer();
    }
  }

  protected async createClassGroup(
    request: CreateClassGroupRequest,
  ): Promise<void> {
    if (await this.facade.createClassGroup(request)) {
      this.closeDrawer();
    }
  }

  protected async createSubject(
    request: CreateAcademicSubjectRequest,
  ): Promise<void> {
    if (await this.facade.createSubject(request)) {
      this.closeDrawer();
    }
  }

  protected showAcademicYearSelector(): boolean {
    return this.activeView() !== 'years';
  }

  protected showLevelSelector(): boolean {
    return this.activeView() === 'classes';
  }
}

function normalizeView(view: string | null): AcademicStructureViewId {
  switch (view) {
    case 'levels':
    case 'classes':
    case 'subjects':
      return view;
    default:
      return 'years';
  }
}

function singularLabel(view: AcademicStructureViewId): string {
  switch (view) {
    case 'years':
      return 'academic year';
    case 'levels':
      return 'level';
    case 'classes':
      return 'class';
    case 'subjects':
      return 'subject';
  }
}

function countBadge(count: number | undefined): string {
  return typeof count === 'number' ? `${count}` : 'Pending';
}

function formatDate(value: string): string {
  const date = new Date(value);

  return Number.isNaN(date.getTime()) ? value : DATE_FORMATTER.format(date);
}

function formatDateTime(value: string): string {
  const date = new Date(value);

  return Number.isNaN(date.getTime()) ? value : DATETIME_FORMATTER.format(date);
}

function viewHeading(
  view: AcademicStructureViewId,
  academicYearName: string,
  levelName: string,
): string {
  switch (view) {
    case 'years':
      return 'Academic year registry and school-window setup.';
    case 'levels':
      return `Levels inside ${academicYearName}.`;
    case 'classes':
      return `Class groups attached to ${levelName}.`;
    case 'subjects':
      return `Subjects available in ${academicYearName}.`;
  }
}

function drawerSummary(
  view: AcademicStructureViewId | null,
  academicYearName: string,
  levelName: string,
): string {
  switch (view) {
    case 'years':
      return 'Create a new tenant-scoped academic year and optionally mark it active.';
    case 'levels':
      return `The new level will be created under ${academicYearName}.`;
    case 'classes':
      return `The new class will be created under ${levelName}.`;
    case 'subjects':
      return `The new subject will be created under ${academicYearName}.`;
    default:
      return '';
  }
}

function mapClassGroupRow(classGroup: ClassGroup): AcademicStructureTableRow {
  return {
    id: classGroup.id,
    cells: [
      {
        value: classGroup.name,
      },
      {
        value: `${classGroup.capacity}`,
        tone: 'accent',
      },
      {
        value: classGroup.room?.trim() || 'Not assigned',
        tone: classGroup.room ? 'default' : 'muted',
      },
      {
        value: formatDateTime(classGroup.createdAt),
        tone: 'muted',
      },
    ],
    detail: classGroup.room?.trim()
      ? `Room ${classGroup.room.trim()} is associated with this class group.`
      : 'No room assignment has been attached to this class group yet.',
  };
}

function mapSubjectRow(subject: AcademicSubject): AcademicStructureTableRow {
  return {
    id: subject.id,
    cells: [
      {
        value: subject.name,
      },
      {
        value: subject.code?.trim() || 'Uncoded',
        tone: subject.code ? 'accent' : 'muted',
      },
      {
        value: `${subject.coefficient}`,
        tone: 'accent',
      },
      {
        value: formatDateTime(subject.createdAt),
        tone: 'muted',
      },
    ],
    detail: subject.code?.trim()
      ? `Subject code ${subject.code.trim()} is available for timetable and grading references.`
      : 'A subject can be created before an internal code is assigned.',
  };
}
