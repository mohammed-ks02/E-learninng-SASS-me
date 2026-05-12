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
import {
  AcademicLevel,
  AcademicSubject,
  AcademicYear,
  ApiPageResult,
  ClassGroup,
  CreateAcademicLevelRequest,
  CreateAcademicSubjectRequest,
  CreateAcademicYearRequest,
  CreateClassGroupRequest,
} from '@frontend/shared-models';
import { firstValueFrom } from 'rxjs';
import {
  AcademicStructureSelectionOption,
  AcademicStructureVm,
  PaginatedResourceState,
  ResourceActionState,
} from './academic-structure.models';
import { AcademicStructureApiService } from './academic-structure.api.service';

const TABLE_PAGE_SIZE = 6;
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

@Injectable()
export class AcademicStructureFacade {
  private readonly api = inject(AcademicStructureApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly academicYearPage = signal(0);
  private readonly levelPage = signal(0);
  private readonly classGroupPage = signal(0);
  private readonly subjectPage = signal(0);

  private readonly academicYearsReload = signal(0);
  private readonly levelsReload = signal(0);
  private readonly classGroupsReload = signal(0);
  private readonly subjectsReload = signal(0);

  private readonly selectedAcademicYearId = signal<string | null>(null);
  private readonly selectedLevelId = signal<string | null>(null);
  private readonly lastUpdatedAt = signal<Date | null>(null);

  private readonly academicYearsState = signal<PaginatedResourceState<AcademicYear>>(
    createIdleState(
      'Academic years load once the browser session resolves the tenant context.',
    ),
  );
  private readonly levelsState = signal<PaginatedResourceState<AcademicLevel>>(
    createIdleState('Select an academic year to review levels.'),
  );
  private readonly classGroupsState = signal<PaginatedResourceState<ClassGroup>>(
    createIdleState('Select a level to review classes.'),
  );
  private readonly subjectsState = signal<PaginatedResourceState<AcademicSubject>>(
    createIdleState('Select an academic year to review subjects.'),
  );

  private readonly academicYearCreateState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly levelCreateState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly classGroupCreateState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly subjectCreateState = signal<ResourceActionState>(
    createIdleActionState(),
  );

  readonly vm = computed<AcademicStructureVm>(() => {
    const tenantId = this.tenantContext.tenantId();
    const academicYearsPage = this.academicYearsState().page;
    const levelsPage = this.levelsState().page;
    const classesPage = this.classGroupsState().page;
    const subjectsPage = this.subjectsState().page;

    return {
      tenantLabel: tenantId ? `Tenant ${compactId(tenantId)}` : 'Tenant pending',
      readinessLabel: this.browser
        ? tenantId
          ? 'Live tenant-service data'
          : 'Tenant context required'
        : 'Awaiting browser hydration',
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first sync'
          : 'Loads after browser hydration',
      metrics: [
        {
          label: 'Academic years',
          value: metricCount(academicYearsPage),
          note: 'Tenant-scoped yearly structures exposed by tenant-service.',
        },
        {
          label: 'Levels',
          value: metricCount(levelsPage),
          note: 'Ordered level catalog under the selected academic year.',
        },
        {
          label: 'Classes',
          value: metricCount(classesPage),
          note: 'Class groups attached to the selected level.',
        },
        {
          label: 'Subjects',
          value: metricCount(subjectsPage),
          note: 'Academic subjects available for the selected year.',
        },
      ],
      selectedAcademicYearId: this.selectedAcademicYearId(),
      selectedLevelId: this.selectedLevelId(),
      academicYearOptions: mapAcademicYearOptions(
        academicYearsPage?.content ?? [],
      ),
      levelOptions: mapLevelOptions(levelsPage?.content ?? []),
      academicYearsState: this.academicYearsState(),
      levelsState: this.levelsState(),
      classesState: this.classGroupsState(),
      subjectsState: this.subjectsState(),
      academicYearCreateState: this.academicYearCreateState(),
      levelCreateState: this.levelCreateState(),
      classGroupCreateState: this.classGroupCreateState(),
      subjectCreateState: this.subjectCreateState(),
    };
  });

  constructor() {
    this.initializeAcademicYearsEffect();
    this.initializeLevelsEffect();
    this.initializeClassGroupsEffect();
    this.initializeSubjectsEffect();
  }

  selectAcademicYear(academicYearId: string | null): void {
    this.selectedAcademicYearId.set(normalizeId(academicYearId));
    this.selectedLevelId.set(null);
    this.levelPage.set(0);
    this.classGroupPage.set(0);
    this.subjectPage.set(0);
  }

  selectLevel(levelId: string | null): void {
    this.selectedLevelId.set(normalizeId(levelId));
    this.classGroupPage.set(0);
  }

  setAcademicYearsPage(page: number): void {
    this.academicYearPage.set(Math.max(0, Math.trunc(page)));
  }

  setLevelsPage(page: number): void {
    this.levelPage.set(Math.max(0, Math.trunc(page)));
  }

  setClassGroupsPage(page: number): void {
    this.classGroupPage.set(Math.max(0, Math.trunc(page)));
  }

  setSubjectsPage(page: number): void {
    this.subjectPage.set(Math.max(0, Math.trunc(page)));
  }

  refreshAll(): void {
    this.academicYearsReload.update((value) => value + 1);
    this.levelsReload.update((value) => value + 1);
    this.classGroupsReload.update((value) => value + 1);
    this.subjectsReload.update((value) => value + 1);
  }

  resetCreateState(
    resource: 'years' | 'levels' | 'classes' | 'subjects',
  ): void {
    switch (resource) {
      case 'years':
        this.academicYearCreateState.set(createIdleActionState());
        return;
      case 'levels':
        this.levelCreateState.set(createIdleActionState());
        return;
      case 'classes':
        this.classGroupCreateState.set(createIdleActionState());
        return;
      case 'subjects':
        this.subjectCreateState.set(createIdleActionState());
        return;
    }
  }

  async createAcademicYear(
    request: CreateAcademicYearRequest,
  ): Promise<boolean> {
    this.academicYearCreateState.set(createSubmittingActionState());

    try {
      const academicYear = await firstValueFrom(
        this.api.createAcademicYear(request),
      );

      this.academicYearCreateState.set(createIdleActionState());
      this.selectedAcademicYearId.set(academicYear.id);
      this.selectedLevelId.set(null);
      this.academicYearPage.set(0);
      this.levelPage.set(0);
      this.subjectPage.set(0);
      this.academicYearsReload.update((value) => value + 1);
      this.levelsReload.update((value) => value + 1);
      this.subjectsReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.academicYearCreateState.set(
        createErrorActionState(
          formatAcademicStructureError(
            error,
            'Academic year creation failed.',
          ),
        ),
      );
      return false;
    }
  }

  async createLevel(request: CreateAcademicLevelRequest): Promise<boolean> {
    const academicYearId = this.selectedAcademicYearId();

    if (!academicYearId) {
      this.levelCreateState.set(
        createErrorActionState('Choose an academic year before creating levels.'),
      );
      return false;
    }

    this.levelCreateState.set(createSubmittingActionState());

    try {
      const level = await firstValueFrom(
        this.api.createLevel(academicYearId, request),
      );

      this.levelCreateState.set(createIdleActionState());
      this.selectedLevelId.set(level.id);
      this.levelPage.set(0);
      this.classGroupPage.set(0);
      this.levelsReload.update((value) => value + 1);
      this.classGroupsReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.levelCreateState.set(
        createErrorActionState(
          formatAcademicStructureError(error, 'Level creation failed.'),
        ),
      );
      return false;
    }
  }

  async createClassGroup(
    request: CreateClassGroupRequest,
  ): Promise<boolean> {
    const levelId = this.selectedLevelId();

    if (!levelId) {
      this.classGroupCreateState.set(
        createErrorActionState('Choose a level before creating classes.'),
      );
      return false;
    }

    this.classGroupCreateState.set(createSubmittingActionState());

    try {
      await firstValueFrom(this.api.createClassGroup(levelId, request));

      this.classGroupCreateState.set(createIdleActionState());
      this.classGroupPage.set(0);
      this.classGroupsReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.classGroupCreateState.set(
        createErrorActionState(
          formatAcademicStructureError(error, 'Class creation failed.'),
        ),
      );
      return false;
    }
  }

  async createSubject(
    request: CreateAcademicSubjectRequest,
  ): Promise<boolean> {
    const academicYearId = this.selectedAcademicYearId();

    if (!academicYearId) {
      this.subjectCreateState.set(
        createErrorActionState('Choose an academic year before creating subjects.'),
      );
      return false;
    }

    this.subjectCreateState.set(createSubmittingActionState());

    try {
      await firstValueFrom(this.api.createSubject(academicYearId, request));

      this.subjectCreateState.set(createIdleActionState());
      this.subjectPage.set(0);
      this.subjectsReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.subjectCreateState.set(
        createErrorActionState(
          formatAcademicStructureError(error, 'Subject creation failed.'),
        ),
      );
      return false;
    }
  }

  private initializeAcademicYearsEffect(): void {
    effect((onCleanup) => {
      const page = this.academicYearPage();
      this.academicYearsReload();

      const gatingState = this.resolveBaseGatingState<AcademicYear>(
        'Academic years load after browser hydration.',
        'Academic years require a signed-in school session.',
        'Academic years require a tenant-scoped session.',
      );

      if (gatingState) {
        this.academicYearsState.set(gatingState);
        this.selectedAcademicYearId.set(null);
        return;
      }

      const currentPage = untracked(() => this.academicYearsState().page);

      this.academicYearsState.set(
        createLoadingState(currentPage, 'Academic years are loading.'),
      );

      const subscription = this.api
        .listAcademicYears({
          page,
          size: TABLE_PAGE_SIZE,
          sort: [
            {
              field: 'startDate',
              direction: 'desc',
            },
          ],
        })
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.academicYearsState.set(
              pageResult.isEmpty
                ? createEmptyState(
                    pageResult,
                    'No academic years are configured for this tenant yet.',
                  )
                : createReadyState(pageResult),
            );

            const nextAcademicYearId = resolveAcademicYearSelection(
              this.selectedAcademicYearId(),
              pageResult.content,
            );

            if (nextAcademicYearId !== this.selectedAcademicYearId()) {
              this.selectAcademicYear(nextAcademicYearId);
            }
          },
          error: (error) => {
            this.academicYearsState.set(
              createErrorState(
                this.academicYearsState().page,
                'Academic years could not be loaded from tenant-service.',
                error,
              ),
            );
            this.selectedAcademicYearId.set(null);
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeLevelsEffect(): void {
    effect((onCleanup) => {
      const academicYearId = this.selectedAcademicYearId();
      const page = this.levelPage();
      this.levelsReload();

      const gatingState = this.resolveBaseGatingState<AcademicLevel>(
        'Levels load after browser hydration.',
        'Levels require a signed-in school session.',
        'Levels require a tenant-scoped session.',
      );

      if (gatingState) {
        this.levelsState.set(gatingState);
        this.selectedLevelId.set(null);
        return;
      }

      if (!academicYearId) {
        this.levelsState.set(
          createIdleState('Select an academic year to review levels.'),
        );
        this.selectedLevelId.set(null);
        return;
      }

      const currentPage = untracked(() => this.levelsState().page);

      this.levelsState.set(
        createLoadingState(currentPage, 'Levels are loading.'),
      );

      const subscription = this.api
        .listLevels(academicYearId, {
          page,
          size: TABLE_PAGE_SIZE,
          sort: [
            {
              field: 'orderIndex',
              direction: 'asc',
            },
            {
              field: 'name',
              direction: 'asc',
            },
          ],
        })
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.levelsState.set(
              pageResult.isEmpty
                ? createEmptyState(
                    pageResult,
                    'No levels are configured for the selected academic year.',
                  )
                : createReadyState(pageResult),
            );

            const nextLevelId = resolveLevelSelection(
              this.selectedLevelId(),
              pageResult.content,
            );

            if (nextLevelId !== this.selectedLevelId()) {
              this.selectLevel(nextLevelId);
            }
          },
          error: (error) => {
            this.levelsState.set(
              createErrorState(
                this.levelsState().page,
                'Levels could not be loaded from tenant-service.',
                error,
              ),
            );
            this.selectedLevelId.set(null);
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeClassGroupsEffect(): void {
    effect((onCleanup) => {
      const levelId = this.selectedLevelId();
      const page = this.classGroupPage();
      this.classGroupsReload();

      const gatingState = this.resolveBaseGatingState<ClassGroup>(
        'Classes load after browser hydration.',
        'Classes require a signed-in school session.',
        'Classes require a tenant-scoped session.',
      );

      if (gatingState) {
        this.classGroupsState.set(gatingState);
        return;
      }

      if (!levelId) {
        this.classGroupsState.set(
          createIdleState('Select a level to review class groups.'),
        );
        return;
      }

      const currentPage = untracked(() => this.classGroupsState().page);

      this.classGroupsState.set(
        createLoadingState(currentPage, 'Classes are loading.'),
      );

      const subscription = this.api
        .listClassGroups(levelId, {
          page,
          size: TABLE_PAGE_SIZE,
          sort: [
            {
              field: 'name',
              direction: 'asc',
            },
          ],
        })
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.classGroupsState.set(
              pageResult.isEmpty
                ? createEmptyState(
                    pageResult,
                    'No classes are configured for the selected level.',
                  )
                : createReadyState(pageResult),
            );
          },
          error: (error) => {
            this.classGroupsState.set(
              createErrorState(
                this.classGroupsState().page,
                'Classes could not be loaded from tenant-service.',
                error,
              ),
            );
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeSubjectsEffect(): void {
    effect((onCleanup) => {
      const academicYearId = this.selectedAcademicYearId();
      const page = this.subjectPage();
      this.subjectsReload();

      const gatingState = this.resolveBaseGatingState<AcademicSubject>(
        'Subjects load after browser hydration.',
        'Subjects require a signed-in school session.',
        'Subjects require a tenant-scoped session.',
      );

      if (gatingState) {
        this.subjectsState.set(gatingState);
        return;
      }

      if (!academicYearId) {
        this.subjectsState.set(
          createIdleState('Select an academic year to review subjects.'),
        );
        return;
      }

      const currentPage = untracked(() => this.subjectsState().page);

      this.subjectsState.set(
        createLoadingState(currentPage, 'Subjects are loading.'),
      );

      const subscription = this.api
        .listSubjects(academicYearId, {
          page,
          size: TABLE_PAGE_SIZE,
          sort: [
            {
              field: 'name',
              direction: 'asc',
            },
          ],
        })
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.subjectsState.set(
              pageResult.isEmpty
                ? createEmptyState(
                    pageResult,
                    'No subjects are configured for the selected academic year.',
                  )
                : createReadyState(pageResult),
            );
          },
          error: (error) => {
            this.subjectsState.set(
              createErrorState(
                this.subjectsState().page,
                'Subjects could not be loaded from tenant-service.',
                error,
              ),
            );
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private resolveBaseGatingState<T>(
    browserMessage: string,
    sessionMessage: string,
    tenantMessage: string,
  ): PaginatedResourceState<T> | null {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();

    if (!this.browser) {
      return createIdleState(browserMessage);
    }

    if (session.status !== 'ready' || !session.isAuthenticated) {
      return createIdleState(sessionMessage);
    }

    if (!tenantId) {
      return createIdleState(tenantMessage);
    }

    return null;
  }
}

function createIdleState<T>(message = ''): PaginatedResourceState<T> {
  return {
    status: 'idle',
    page: null,
    message,
  };
}

function createLoadingState<T>(
  page: ApiPageResult<T> | null,
  message: string,
): PaginatedResourceState<T> {
  return {
    status: 'loading',
    page,
    message,
  };
}

function createReadyState<T>(
  page: ApiPageResult<T>,
): PaginatedResourceState<T> {
  return {
    status: 'ready',
    page,
    message: '',
  };
}

function createEmptyState<T>(
  page: ApiPageResult<T>,
  message: string,
): PaginatedResourceState<T> {
  return {
    status: 'empty',
    page,
    message,
  };
}

function createErrorState<T>(
  page: ApiPageResult<T> | null,
  fallbackMessage: string,
  error: unknown,
): PaginatedResourceState<T> {
  return {
    status: 'error',
    page,
    message: formatAcademicStructureError(error, fallbackMessage),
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

function resolveAcademicYearSelection(
  currentAcademicYearId: string | null,
  academicYears: readonly AcademicYear[],
): string | null {
  if (!academicYears.length) {
    return null;
  }

  const existingSelection = academicYears.find(
    (academicYear) => academicYear.id === currentAcademicYearId,
  );

  if (existingSelection) {
    return existingSelection.id;
  }

  const activeAcademicYear = academicYears.find(
    (academicYear) => academicYear.active,
  );

  return activeAcademicYear?.id ?? academicYears[0]?.id ?? null;
}

function resolveLevelSelection(
  currentLevelId: string | null,
  levels: readonly AcademicLevel[],
): string | null {
  if (!levels.length) {
    return null;
  }

  const existingSelection = levels.find((level) => level.id === currentLevelId);

  return existingSelection?.id ?? levels[0]?.id ?? null;
}

function mapAcademicYearOptions(
  academicYears: readonly AcademicYear[],
): readonly AcademicStructureSelectionOption[] {
  return academicYears.map((academicYear) => ({
    id: academicYear.id,
    label: academicYear.name,
    description: `${formatDate(academicYear.startDate)} to ${formatDate(academicYear.endDate)}${academicYear.active ? ' - active' : ''}`,
  }));
}

function mapLevelOptions(
  levels: readonly AcademicLevel[],
): readonly AcademicStructureSelectionOption[] {
  return levels.map((level) => ({
    id: level.id,
    label: level.name,
    description: `Order ${level.orderIndex}`,
  }));
}

function metricCount<T>(page: ApiPageResult<T> | null): string {
  if (!page) {
    return 'Pending';
  }

  return `${page.totalElements}`;
}

function compactId(value: string): string {
  return value.length <= 10
    ? value
    : `${value.slice(0, 6)}...${value.slice(-4)}`;
}

function normalizeId(value: string | null): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

function formatDate(value: string | null | undefined): string {
  const date = value ? new Date(value) : null;

  return date && !Number.isNaN(date.getTime())
    ? DATE_FORMATTER.format(date)
    : 'Unknown';
}

function formatAcademicStructureError(
  error: unknown,
  fallbackMessage: string,
): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The tenant-service gateway is currently unreachable.';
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
