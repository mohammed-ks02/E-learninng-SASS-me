import { Component, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import {
  SegmentedTabItem,
  SegmentedTabsComponent,
  StatCardComponent,
  StatusBadgeComponent,
} from '@frontend/ui';
import { map } from 'rxjs';
import { FinanceFacade } from '../finance.facade';
import {
  FinanceInvoiceRecord,
  FinanceInvoicesQuery,
  FinanceWorkspaceView,
} from '../finance.models';
import { FinanceGenerateInvoicePageComponent } from '../finance-generate-invoice-page/finance-generate-invoice-page.component';
import { FinanceInvoiceDetailPageComponent } from '../finance-invoice-detail-page/finance-invoice-detail-page.component';
import { FinanceInvoicesPageComponent } from '../finance-invoices-page/finance-invoices-page.component';
import {
  DEFAULT_FINANCE_INVOICES_QUERY,
  compactId,
  normalizeFinanceId,
  normalizeFinanceQueryText,
  normalizeFinanceView,
  normalizePageNumber,
} from '../finance.utils';

interface FinanceRouteState {
  requestedView: FinanceWorkspaceView | null;
  query: FinanceInvoicesQuery;
  invoiceId: string | null;
}

@Component({
  selector: 'lib-finance-workspace-page',
  imports: [
    FinanceGenerateInvoicePageComponent,
    FinanceInvoiceDetailPageComponent,
    FinanceInvoicesPageComponent,
    SegmentedTabsComponent,
    StatCardComponent,
    StatusBadgeComponent,
  ],
  providers: [FinanceFacade],
  templateUrl: './finance-workspace-page.component.html',
  styleUrl: './finance-workspace-page.component.css',
})
export class FinanceWorkspacePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(FinanceFacade);
  private readonly routeState = toSignal(
    this.route.queryParamMap.pipe(map((queryParamMap) => readRouteState(queryParamMap))),
    {
      initialValue: readRouteState(this.route.snapshot.queryParamMap),
    },
  );

  readonly vm = this.facade.vm;
  readonly defaultView = computed<FinanceWorkspaceView>(() =>
    this.vm().canReadInvoices ? 'invoices' : 'generate',
  );
  readonly activeView = computed<FinanceWorkspaceView>(() => {
    const requestedView = this.routeState().requestedView;

    if (!requestedView) {
      return this.defaultView();
    }

    if (requestedView === 'invoices' && !this.vm().canReadInvoices) {
      return 'generate';
    }

    if (requestedView === 'generate' && !this.vm().canGenerateInvoices) {
      return this.defaultView();
    }

    return requestedView;
  });
  readonly selectedInvoiceId = computed(() =>
    this.activeView() === 'invoices' ? this.routeState().invoiceId : null,
  );
  readonly detailOpen = computed(() => this.selectedInvoiceId() !== null);
  readonly tabs = computed<readonly SegmentedTabItem[]>(() => [
    {
      id: 'generate',
      label: 'Generate',
      badge: this.vm().canGenerateInvoices ? 'Ready' : 'Hidden',
      description: 'Issue invoices through the finance-service generate endpoint.',
      disabled: !this.vm().canGenerateInvoices,
    },
    {
      id: 'invoices',
      label: 'Invoices',
      badge: countBadge(this.vm().invoicesState.page?.totalElements),
      description: 'Accounting queue, detail, and invoice-scoped payments.',
      disabled: !this.vm().canReadInvoices,
    },
  ]);
  readonly viewSummary = computed(() => {
    if (this.activeView() === 'generate') {
      return 'Issue tenant invoices with optional idempotency keys while keeping queue review and payment capture aligned to the backend finance policy.';
    }

    if (this.detailOpen()) {
      return 'Review one invoice, record payments against that invoice only, and keep receipt generation asynchronous instead of blocking the accounting workflow.';
    }

    return 'Filter and page through tenant invoices before opening one record for amount, status, and payment follow-up.';
  });
  readonly metrics = computed(() => [
    {
      label: 'Invoices',
      value: countBadge(this.vm().invoicesState.page?.totalElements),
      note: 'Invoice rows returned by the current tenant-scoped finance filter.',
    },
    {
      label: 'Focus',
      value: this.detailOpen()
        ? compactId(this.selectedInvoiceId())
        : this.activeView() === 'generate'
          ? 'Generate'
          : 'Queue',
      note: this.detailOpen()
        ? 'The selected invoice remains in focus while payment history refreshes.'
        : 'Invoice list filters remain stable while switching between finance views.',
    },
    {
      label: 'Payments',
      value: this.detailOpen()
        ? countBadge(this.vm().paymentsState.page?.totalElements)
        : 'Awaiting',
      note: this.detailOpen()
        ? 'Recorded payments stay attached to the selected invoice.'
        : 'Open one invoice to inspect payment history and record new collections.',
    },
  ] as const);

  constructor() {
    effect(() => {
      this.facade.setInvoicesQuery(this.routeState().query);
      this.facade.setInvoiceId(this.selectedInvoiceId());
    });
  }

  protected refresh(): void {
    if (this.vm().canReadInvoices) {
      this.facade.refreshInvoices();
    }

    if (this.detailOpen()) {
      this.facade.refreshSelectedInvoiceContext();
    }
  }

  protected async changeView(view: string): Promise<void> {
    const nextView = normalizeFinanceView(view) ?? this.defaultView();
    await this.navigate(nextView, this.routeState().query, null);
  }

  protected async openInvoice(invoiceId: string): Promise<void> {
    await this.navigate('invoices', this.routeState().query, invoiceId);
  }

  protected async updateListQuery(query: FinanceInvoicesQuery): Promise<void> {
    await this.navigate('invoices', query, null);
  }

  protected async closeInvoice(): Promise<void> {
    await this.navigate('invoices', this.routeState().query, null);
  }

  protected async handleInvoiceGenerated(
    invoice: FinanceInvoiceRecord,
  ): Promise<void> {
    if (!this.vm().canReadInvoices) {
      return;
    }

    await this.navigate(
      'invoices',
      {
        ...this.routeState().query,
        studentId: invoice.studentId,
        page: 0,
      },
      invoice.id,
    );
  }

  private navigate(
    view: FinanceWorkspaceView,
    query: FinanceInvoicesQuery,
    invoiceId: string | null,
  ): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: view === this.defaultView() ? null : view,
        studentId:
          query.studentId === DEFAULT_FINANCE_INVOICES_QUERY.studentId
            ? null
            : query.studentId,
        page:
          query.page === DEFAULT_FINANCE_INVOICES_QUERY.page ? null : query.page,
        invoiceId,
      },
    });
  }
}

function readRouteState(queryParamMap: ParamMap): FinanceRouteState {
  return {
    requestedView: normalizeFinanceView(queryParamMap.get('view')),
    query: {
      studentId: normalizeFinanceQueryText(queryParamMap.get('studentId')),
      page: normalizePageNumber(queryParamMap.get('page')),
      size: DEFAULT_FINANCE_INVOICES_QUERY.size,
    },
    invoiceId: normalizeFinanceId(queryParamMap.get('invoiceId')),
  };
}

function countBadge(count: number | undefined): string {
  return typeof count === 'number' ? `${count}` : 'Pending';
}
