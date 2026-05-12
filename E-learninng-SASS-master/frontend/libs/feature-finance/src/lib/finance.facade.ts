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
import { FinanceApiService } from './finance.api.service';
import {
  FinanceInvoiceRecord,
  FinanceInvoicesQuery,
  FinancePaymentRecord,
  FinanceVm,
  GenerateFinanceInvoicePayload,
  PaginatedResourceState,
  RecordFinancePaymentPayload,
  ResourceActionState,
  ResourceState,
} from './finance.models';
import {
  DEFAULT_FINANCE_INVOICES_QUERY,
  DEFAULT_FINANCE_PAYMENTS_PAGE_SIZE,
  canInvoiceAcceptPayment,
  compactId,
  sameFinanceInvoicesQuery,
} from './finance.utils';

const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class FinanceFacade {
  private readonly api = inject(FinanceApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly invoicesQuery = signal<FinanceInvoicesQuery>(
    DEFAULT_FINANCE_INVOICES_QUERY,
  );
  private readonly selectedInvoiceId = signal<string | null>(null);
  private readonly paymentsPage = signal(0);
  private readonly invoicesReload = signal(0);
  private readonly invoiceReload = signal(0);
  private readonly paymentsReload = signal(0);
  private readonly lastUpdatedAt = signal<Date | null>(null);
  private readonly actionNotice = signal('');

  private readonly invoicesState = signal<PaginatedResourceState<FinanceInvoiceRecord>>(
    createIdlePaginatedState(
      'Invoice queue loading starts after the browser session resolves the tenant context.',
    ),
  );
  private readonly invoiceState = signal<ResourceState<FinanceInvoiceRecord>>(
    createIdleResourceState('Select one invoice to inspect invoice-scoped collections.'),
  );
  private readonly paymentsState = signal<PaginatedResourceState<FinancePaymentRecord>>(
    createIdlePaginatedState('Select one invoice to inspect recorded payments.'),
  );
  private readonly generateInvoiceState = signal<ResourceActionState>(
    createIdleActionState(),
  );
  private readonly recordPaymentState = signal<ResourceActionState>(
    createIdleActionState(),
  );

  readonly vm = computed<FinanceVm>(() => {
    const session = this.authSession.session();
    const tenantId = this.tenantContext.tenantId();
    const selectedInvoice =
      this.invoiceState().data ??
      this.invoicesState()
        .page?.content.find((candidate) => candidate.id === this.selectedInvoiceId()) ??
      null;
    const hasAccountingRole = session.roles.includes('ACCOUNTING');
    const hasSchoolAdminRole = session.roles.includes('SCHOOL_ADMIN');
    const canGenerateInvoices = hasAccountingRole || hasSchoolAdminRole;
    const canReadInvoices = hasAccountingRole;
    const selectedInvoicePayable = canInvoiceAcceptPayment(selectedInvoice);

    return {
      tenantLabel: tenantId ? `Tenant ${compactId(tenantId)}` : 'Tenant pending',
      roleLabel:
        session.roles.length > 0 ? session.roles.join(', ') : 'No active role',
      actorLabel: session.actorId ? compactId(session.actorId) : 'Actor pending',
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first finance sync'
          : 'Loads after browser hydration',
      invoicesQuery: this.invoicesQuery(),
      selectedInvoiceId: this.selectedInvoiceId(),
      selectedInvoice,
      paymentsPage: this.paymentsPage(),
      invoicesState: this.invoicesState(),
      invoiceState: this.invoiceState(),
      paymentsState: this.paymentsState(),
      generateInvoiceState: this.generateInvoiceState(),
      recordPaymentState: this.recordPaymentState(),
      actionNotice: this.actionNotice(),
      hasAccountingRole,
      hasSchoolAdminRole,
      canGenerateInvoices,
      canReadInvoices,
      canRecordPayments: hasAccountingRole && selectedInvoicePayable,
      selectedInvoicePayable,
    };
  });

  constructor() {
    this.initializeInvoicesEffect();
    this.initializeInvoiceDetailEffect();
    this.initializePaymentsEffect();
  }

  setInvoicesQuery(nextQuery: FinanceInvoicesQuery): void {
    if (sameFinanceInvoicesQuery(this.invoicesQuery(), nextQuery)) {
      return;
    }

    this.invoicesQuery.set(nextQuery);
  }

  setInvoiceId(invoiceId: string | null): void {
    if (invoiceId === this.selectedInvoiceId()) {
      return;
    }

    this.selectedInvoiceId.set(invoiceId);
    this.paymentsPage.set(0);
    this.actionNotice.set('');
    this.resetActionState('recordPayment');
  }

  setPaymentsPage(page: number): void {
    this.paymentsPage.set(Math.max(0, Math.trunc(page)));
  }

  refreshInvoices(): void {
    this.invoicesReload.update((value) => value + 1);
  }

  refreshSelectedInvoiceContext(): void {
    this.invoiceReload.update((value) => value + 1);
    this.paymentsReload.update((value) => value + 1);
  }

  resetActionState(action: 'generateInvoice' | 'recordPayment'): void {
    switch (action) {
      case 'generateInvoice':
        this.generateInvoiceState.set(createIdleActionState());
        return;
      case 'recordPayment':
        this.recordPaymentState.set(createIdleActionState());
        return;
    }
  }

  async generateInvoice(
    payload: GenerateFinanceInvoicePayload,
  ): Promise<FinanceInvoiceRecord | null> {
    if (!this.vm().canGenerateInvoices) {
      this.generateInvoiceState.set(
        createErrorActionState(
          'Invoice generation is available to SCHOOL_ADMIN and ACCOUNTING roles only.',
        ),
      );
      return null;
    }

    this.actionNotice.set('');
    this.generateInvoiceState.set(createSubmittingActionState());

    try {
      const invoice = await firstValueFrom(this.api.generateInvoice(payload));

      this.generateInvoiceState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set(
        this.vm().canReadInvoices
          ? 'Invoice generated. The accounting queue is refreshing.'
          : 'Invoice generated. Accounting can continue collection follow-up from the invoice queue.',
      );
      this.invoicesReload.update((value) => value + 1);
      return invoice;
    } catch (error) {
      this.generateInvoiceState.set(
        createErrorActionState(
          formatFinanceError(error, 'Invoice generation failed.'),
        ),
      );
      return null;
    }
  }

  async recordPayment(
    payload: RecordFinancePaymentPayload,
  ): Promise<FinancePaymentRecord | null> {
    const selectedInvoice = this.vm().selectedInvoice;

    if (!selectedInvoice) {
      this.recordPaymentState.set(
        createErrorActionState('Select one invoice before recording a payment.'),
      );
      return null;
    }

    if (!this.vm().canRecordPayments) {
      this.recordPaymentState.set(
        createErrorActionState(
          'Only ACCOUNTING can record payments against an open invoice.',
        ),
      );
      return null;
    }

    this.actionNotice.set('');
    this.recordPaymentState.set(createSubmittingActionState());

    try {
      const payment = await firstValueFrom(
        this.api.recordPayment(selectedInvoice.id, payload),
      );

      this.recordPaymentState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set(
        payment.receiptGeneratedAt
          ? 'Payment recorded and receipt generation has already completed.'
          : 'Payment recorded. Receipt generation continues in the background.',
      );
      this.invoicesReload.update((value) => value + 1);
      this.invoiceReload.update((value) => value + 1);
      this.paymentsReload.update((value) => value + 1);
      return payment;
    } catch (error) {
      this.recordPaymentState.set(
        createErrorActionState(
          formatFinanceError(error, 'Payment recording failed.'),
        ),
      );
      return null;
    }
  }

  private initializeInvoicesEffect(): void {
    effect((onCleanup) => {
      const currentQuery = this.invoicesQuery();
      this.invoicesReload();
      const session = this.authSession.session();

      const gatingState = this.resolveBasePaginatedGatingState<FinanceInvoiceRecord>(
        'Invoice queue loads after browser hydration.',
        'Invoice queue requires a signed-in school session.',
        'Invoice queue requires a tenant-scoped session.',
      );

      if (gatingState) {
        this.invoicesState.set(gatingState);
        return;
      }

      if (!session.roles.includes('ACCOUNTING')) {
        this.invoicesState.set(
          createIdlePaginatedState(
            'Invoice list and detail remain accounting-only in the current backend policy.',
          ),
        );
        return;
      }

      const currentPage = untracked(() => this.invoicesState().page);
      this.invoicesState.set(
        createLoadingPaginatedState(currentPage, 'Invoice queue is loading.'),
      );

      const subscription = this.api.listInvoices(currentQuery).subscribe({
        next: (pageResult) => {
          this.lastUpdatedAt.set(new Date());
          this.invoicesState.set(
            pageResult.isEmpty
              ? createEmptyPaginatedState(
                  pageResult,
                  currentQuery.studentId
                    ? 'No invoices match the current student filter.'
                    : 'No invoices are available for the current tenant yet.',
                )
              : createReadyPaginatedState(pageResult),
          );
        },
        error: (error) => {
          this.invoicesState.set(
            createErrorPaginatedState(
              this.invoicesState().page,
              'Invoice queue could not be loaded from the finance service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializeInvoiceDetailEffect(): void {
    effect((onCleanup) => {
      const invoiceId = this.selectedInvoiceId();
      this.invoiceReload();
      const session = this.authSession.session();

      const gatingState = this.resolveBaseResourceGatingState<FinanceInvoiceRecord>(
        'Invoice detail loads after browser hydration.',
        'Invoice detail requires a signed-in school session.',
        'Invoice detail requires a tenant-scoped session.',
      );

      if (gatingState) {
        this.invoiceState.set(gatingState);
        return;
      }

      if (!session.roles.includes('ACCOUNTING')) {
        this.invoiceState.set(
          createIdleResourceState(
            'Invoice detail remains accounting-only in the current backend policy.',
          ),
        );
        return;
      }

      if (!invoiceId) {
        this.invoiceState.set(
          createIdleResourceState(
            'Select one invoice to inspect invoice-scoped collections.',
          ),
        );
        return;
      }

      const currentData = untracked(() => this.invoiceState().data);
      this.invoiceState.set(
        createLoadingResourceState(currentData, 'Invoice detail is loading.'),
      );

      const subscription = this.api.getInvoice(invoiceId).subscribe({
        next: (invoice) => {
          this.lastUpdatedAt.set(new Date());
          this.invoiceState.set(createReadyResourceState(invoice));
        },
        error: (error) => {
          this.invoiceState.set(
            createErrorResourceState(
              this.invoiceState().data,
              'Invoice detail could not be loaded from the finance service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private initializePaymentsEffect(): void {
    effect((onCleanup) => {
      const invoiceId = this.selectedInvoiceId();
      const page = this.paymentsPage();
      this.paymentsReload();
      const session = this.authSession.session();

      const gatingState =
        this.resolveBasePaginatedGatingState<FinancePaymentRecord>(
          'Payments load after browser hydration.',
          'Payments require a signed-in school session.',
          'Payments require a tenant-scoped session.',
        );

      if (gatingState) {
        this.paymentsState.set(gatingState);
        return;
      }

      if (!session.roles.includes('ACCOUNTING')) {
        this.paymentsState.set(
          createIdlePaginatedState(
            'Invoice payments remain accounting-only in the current backend policy.',
          ),
        );
        return;
      }

      if (!invoiceId) {
        this.paymentsState.set(
          createIdlePaginatedState('Select one invoice to inspect recorded payments.'),
        );
        return;
      }

      const currentPage = untracked(() => this.paymentsState().page);
      this.paymentsState.set(
        createLoadingPaginatedState(currentPage, 'Invoice payments are loading.'),
      );

      const subscription = this.api
        .listPayments(invoiceId, page, DEFAULT_FINANCE_PAYMENTS_PAGE_SIZE)
        .subscribe({
          next: (pageResult) => {
            this.lastUpdatedAt.set(new Date());
            this.paymentsState.set(
              pageResult.isEmpty
                ? createEmptyPaginatedState(
                    pageResult,
                    'No payments have been recorded for this invoice yet.',
                  )
                : createReadyPaginatedState(pageResult),
            );
          },
          error: (error) => {
            this.paymentsState.set(
              createErrorPaginatedState(
                this.paymentsState().page,
                'Invoice payments could not be loaded from the finance service.',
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
    message: formatFinanceError(error, fallbackMessage),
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
    message: formatFinanceError(error, fallbackMessage),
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

function formatFinanceError(error: unknown, fallbackMessage: string): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The finance gateway is currently unreachable.';
    }

    if (normalizedError.status === 403) {
      return 'The current role cannot access this finance operation.';
    }

    if (normalizedError.status === 404) {
      return 'This finance record is not available in the current tenant scope.';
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
