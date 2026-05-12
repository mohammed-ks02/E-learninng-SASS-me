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
import { AdmissionsApiService } from './admissions.api.service';
import {
  AdmissionDocumentRecord,
  AdmissionRecord,
  ApprovedStudentRecord,
  ApproveAdmissionPayload,
  AdmissionsListQuery,
  AdmissionsVm,
  PaginatedResourceState,
  RejectAdmissionPayload,
  ResourceActionState,
  ResourceState,
} from './admissions.models';
import {
  canApproveAdmission,
  canRejectAdmission,
  canReviewAdmission,
  compactId,
  DEFAULT_ADMISSIONS_QUERY,
  sameAdmissionsQuery,
} from './admissions.utils';

const DOCUMENTS_PAGE_SIZE = 5;
const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class AdmissionsFacade {
  private readonly api = inject(AdmissionsApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly query = signal<AdmissionsListQuery>(DEFAULT_ADMISSIONS_QUERY);
  private readonly selectedAdmissionId = signal<string | null>(null);
  private readonly documentsPage = signal(0);

  private readonly listReload = signal(0);
  private readonly detailReload = signal(0);
  private readonly documentsReload = signal(0);
  private readonly lastUpdatedAt = signal<Date | null>(null);
  private readonly latestApprovedStudent = signal<ApprovedStudentRecord | null>(null);
  private readonly actionNotice = signal('');

  private readonly listState = signal<PaginatedResourceState<AdmissionRecord>>(
    createIdlePaginatedState(
      'Admissions load after the browser session resolves the tenant context.',
    ),
  );
  private readonly detailState = signal<ResourceState<AdmissionRecord>>(
    createIdleResourceState('Select an admission from the queue to review details.'),
  );
  private readonly documentsState = signal<PaginatedResourceState<AdmissionDocumentRecord>>(
    createIdlePaginatedState('Open one admission to review its document references.'),
  );

  private readonly reviewState = signal<ResourceActionState>(createIdleActionState());
  private readonly approveState = signal<ResourceActionState>(createIdleActionState());
  private readonly rejectState = signal<ResourceActionState>(createIdleActionState());

  readonly vm = computed<AdmissionsVm>(() => {
    const tenantId = this.tenantContext.tenantId();
    const detail = this.detailState().data;

    return {
      tenantLabel: tenantId ? `Tenant ${compactId(tenantId)}` : 'Tenant pending',
      readinessLabel: this.browser
        ? tenantId
          ? 'Live SIS workflow'
          : 'Tenant context required'
        : 'Awaiting browser hydration',
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first sync'
          : 'Loads after browser hydration',
      query: this.query(),
      listState: this.listState(),
      detailState: this.detailState(),
      documentsState: this.documentsState(),
      latestApprovedStudent: this.latestApprovedStudent(),
      actionNotice: this.actionNotice(),
      reviewState: this.reviewState(),
      approveState: this.approveState(),
      rejectState: this.rejectState(),
      canReview: detail ? canReviewAdmission(detail.status) : false,
      canApprove: detail ? canApproveAdmission(detail.status) : false,
      canReject: detail ? canRejectAdmission(detail.status) : false,
    };
  });

  constructor() {
    this.initializeListEffect();
    this.initializeDetailEffect();
    this.initializeDocumentsEffect();
  }

  setQuery(nextQuery: AdmissionsListQuery): void {
    if (sameAdmissionsQuery(this.query(), nextQuery)) {
      return;
    }

    this.query.set(nextQuery);
  }

  setAdmissionId(admissionId: string | null): void {
    const normalizedAdmissionId = normalizeId(admissionId);

    if (normalizedAdmissionId === this.selectedAdmissionId()) {
      return;
    }

    this.selectedAdmissionId.set(normalizedAdmissionId);
    this.documentsPage.set(0);
    this.latestApprovedStudent.set(null);
    this.actionNotice.set('');
    this.resetActionState('review');
    this.resetActionState('approve');
    this.resetActionState('reject');
  }

  setDocumentsPage(page: number): void {
    this.documentsPage.set(Math.max(0, Math.trunc(page)));
  }

  refreshList(): void {
    this.listReload.update((value) => value + 1);
  }

  refreshCurrentAdmission(): void {
    this.detailReload.update((value) => value + 1);
    this.documentsReload.update((value) => value + 1);
  }

  resetActionState(action: 'review' | 'approve' | 'reject'): void {
    switch (action) {
      case 'review':
        this.reviewState.set(createIdleActionState());
        return;
      case 'approve':
        this.approveState.set(createIdleActionState());
        return;
      case 'reject':
        this.rejectState.set(createIdleActionState());
        return;
    }
  }

  async reviewAdmission(): Promise<boolean> {
    const admissionId = this.selectedAdmissionId();

    if (!admissionId) {
      this.reviewState.set(
        createErrorActionState('Choose an admission before requesting review.'),
      );
      return false;
    }

    this.actionNotice.set('');
    this.reviewState.set(createSubmittingActionState());

    try {
      const updatedAdmission = await firstValueFrom(
        this.api.reviewAdmission(admissionId),
      );

      this.reviewState.set(createIdleActionState());
      this.detailState.set(createReadyResourceState(updatedAdmission));
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set('Admission moved to under review.');
      this.listReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.reviewState.set(
        createErrorActionState(
          formatAdmissionsError(error, 'Admission review failed.'),
        ),
      );
      return false;
    }
  }

  async approveAdmission(payload: ApproveAdmissionPayload): Promise<boolean> {
    const admissionId = this.selectedAdmissionId();

    if (!admissionId) {
      this.approveState.set(
        createErrorActionState('Choose an admission before approving it.'),
      );
      return false;
    }

    this.actionNotice.set('');
    this.approveState.set(createSubmittingActionState());
    const currentDetail = untracked(() => this.detailState().data);
    this.detailState.set(
      createLoadingResourceState(
        currentDetail,
        'Refreshing admission after approval.',
      ),
    );

    try {
      const student = await firstValueFrom(
        this.api.approveAdmission(admissionId, payload),
      );

      this.latestApprovedStudent.set(student);
      this.approveState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set('Admission approved and student record created.');
      this.listReload.update((value) => value + 1);
      this.detailReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.detailState.set(
        currentDetail
          ? createReadyResourceState(currentDetail)
          : createIdleResourceState('Select an admission from the queue to review details.'),
      );
      this.approveState.set(
        createErrorActionState(
          formatAdmissionsError(error, 'Admission approval failed.'),
        ),
      );
      return false;
    }
  }

  async rejectAdmission(payload: RejectAdmissionPayload): Promise<boolean> {
    const admissionId = this.selectedAdmissionId();

    if (!admissionId) {
      this.rejectState.set(
        createErrorActionState('Choose an admission before rejecting it.'),
      );
      return false;
    }

    this.actionNotice.set('');
    this.rejectState.set(createSubmittingActionState());

    try {
      const updatedAdmission = await firstValueFrom(
        this.api.rejectAdmission(admissionId, payload),
      );

      this.rejectState.set(createIdleActionState());
      this.detailState.set(createReadyResourceState(updatedAdmission));
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set('Admission rejected with the provided reason.');
      this.latestApprovedStudent.set(null);
      this.listReload.update((value) => value + 1);
      return true;
    } catch (error) {
      this.rejectState.set(
        createErrorActionState(
          formatAdmissionsError(error, 'Admission rejection failed.'),
        ),
      );
      return false;
    }
  }

  private initializeListEffect(): void {
    effect((onCleanup) => {
      const currentQuery = this.query();
      this.listReload();

      const gatingState = this.resolveBasePaginatedGatingState<AdmissionRecord>(
        'Admissions load after browser hydration.',
        'Admissions require a signed-in school session.',
        'Admissions require a tenant-scoped session.',
      );

      if (gatingState) {
        this.listState.set(gatingState);
        return;
      }

      const currentPage = untracked(() => this.listState().page);
      this.listState.set(
        createLoadingPaginatedState(currentPage, 'Admissions are loading.'),
      );

      const subscription = this.api.listAdmissions(currentQuery).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          this.listState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  'No admissions match the current queue filter.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.listState.set(
            createErrorPaginatedState(
              this.listState().page,
              'Admissions could not be loaded from SIS.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeDetailEffect(): void {
    effect((onCleanup) => {
      const admissionId = this.selectedAdmissionId();
      this.detailReload();

      const gatingState = this.resolveBaseResourceGatingState<AdmissionRecord>(
        'Admission details load after browser hydration.',
        'Admission details require a signed-in school session.',
        'Admission details require a tenant-scoped session.',
      );

      if (gatingState) {
        this.detailState.set(gatingState);
        return;
      }

      if (!admissionId) {
        this.detailState.set(
          createIdleResourceState(
            'Select an admission from the queue to review details.',
          ),
        );
        return;
      }

      const currentData = untracked(() => this.detailState().data);
      this.detailState.set(
        createLoadingResourceState(currentData, 'Admission details are loading.'),
      );

      const subscription = this.api.getAdmission(admissionId).subscribe({
        next: (admission) => {
          this.lastUpdatedAt.set(new Date());
          this.detailState.set(createReadyResourceState(admission));
        },
        error: (error) => {
          this.detailState.set(
            createErrorResourceState(
              this.detailState().data,
              'Admission details could not be loaded from SIS.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeDocumentsEffect(): void {
    effect((onCleanup) => {
      const admissionId = this.selectedAdmissionId();
      const page = this.documentsPage();
      this.documentsReload();

      const gatingState = this.resolveBasePaginatedGatingState<AdmissionDocumentRecord>(
        'Admission documents load after browser hydration.',
        'Admission documents require a signed-in school session.',
        'Admission documents require a tenant-scoped session.',
      );

      if (gatingState) {
        this.documentsState.set(gatingState);
        return;
      }

      if (!admissionId) {
        this.documentsState.set(
          createIdlePaginatedState(
            'Open one admission to review its document references.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.documentsState().page);
      this.documentsState.set(
        createLoadingPaginatedState(
          currentPage,
          'Admission documents are loading.',
        ),
      );

      const subscription = this.api
        .listAdmissionDocuments(admissionId, page, DOCUMENTS_PAGE_SIZE)
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.documentsState.set(
              pageResult.isEmpty
                ? createEmptyPaginatedState(
                    pageResult,
                    'No documents are attached to this admission yet.',
                  )
                : createReadyPaginatedState(pageResult),
            );
          },
          error: (error) => {
            this.documentsState.set(
              createErrorPaginatedState(
                this.documentsState().page,
                'Admission documents could not be loaded from SIS.',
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

  private resolveBaseResourceGatingState<T>(
    browserMessage: string,
    sessionMessage: string,
    tenantMessage: string,
  ): ResourceState<T> | null {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();

    if (!this.browser) {
      return createIdleResourceState(browserMessage);
    }

    if (session.status !== 'ready' || !session.isAuthenticated) {
      return createIdleResourceState(sessionMessage);
    }

    if (!tenantId) {
      return createIdleResourceState(tenantMessage);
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
    message: formatAdmissionsError(error, fallbackMessage),
  };
}

function createIdleResourceState<T>(message = ''): ResourceState<T> {
  return {
    status: 'idle',
    data: null,
    message,
  };
}

function createLoadingResourceState<T>(
  data: T | null,
  message: string,
): ResourceState<T> {
  return {
    status: 'loading',
    data,
    message,
  };
}

function createReadyResourceState<T>(data: T): ResourceState<T> {
  return {
    status: 'ready',
    data,
    message: '',
  };
}

function createErrorResourceState<T>(
  data: T | null,
  fallbackMessage: string,
  error: unknown,
): ResourceState<T> {
  return {
    status: 'error',
    data,
    message: formatAdmissionsError(error, fallbackMessage),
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

function formatAdmissionsError(
  error: unknown,
  fallbackMessage: string,
): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The SIS gateway is currently unreachable.';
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
